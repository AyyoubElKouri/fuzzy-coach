package com.ayyoub.fuzzycoach.players;

import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Thin API-Football client using the JDK HTTP client.
 *
 * <p>Only the backend calls the provider. The API key travels in the {@code x-apisports-key}
 * header and is never exposed to the browser.
 */
@Component
public class ApiFootballClient implements FootballDataProvider {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private static final int MAX_RESULTS = 20;

    private final ApiFootballProperties properties;

    private final HttpClient httpClient;

    /**
     * Creates the client.
     *
     * @param properties integration properties
     */
    public ApiFootballClient(ApiFootballProperties properties) {
        this.properties = properties;
        this.httpClient =
                HttpClient.newBuilder().connectTimeout(properties.timeout()).build();
    }

    @Override
    public List<PlayerSummary> search(String name, int league, int season) {
        JsonNode root =
                get("/players?search=" + encode(name) + "&league=" + league + "&season=" + season);
        List<PlayerSummary> players = new ArrayList<>();

        for (JsonNode item : root.path("response")) {
            players.add(toSummary(item));

            if (players.size() == MAX_RESULTS) {
                break;
            }
        }

        return List.copyOf(players);
    }

    @Override
    public PlayerStatisticsData statistics(String playerId, int season) {
        JsonNode root = get("/players?id=" + encode(playerId) + "&season=" + season);
        JsonNode response = root.path("response");

        if (!response.isArray() || response.size() == 0) {
            throw new ApiFootballException(
                    "Aucune statistique API-Football pour ce joueur sur la saison " + season
                            + " (saisons du plan gratuit : "
                            + ApiFootballProperties.FREE_PLAN_SEASONS + ").");
        }

        JsonNode entry = response.get(0);
        JsonNode statistics = entry.path("statistics");

        if (!statistics.isArray() || statistics.size() == 0) {
            throw new ApiFootballException(
                    "Aucune statistique détaillée pour ce joueur sur la saison " + season + ".");
        }

        int appearances = 0;
        int minutes = 0;
        int goals = 0;
        int shotsOnTarget = 0;
        int shotsTotal = 0;
        int dribblesSucceeded = 0;
        int dribblesAttempted = 0;
        int duelsWon = 0;
        int duelsTotal = 0;

        for (JsonNode line : statistics) {
            appearances += appearances(line.path("games"));
            minutes += integer(line.path("games"), "minutes");
            goals += integer(line.path("goals"), "total");
            shotsOnTarget += integer(line.path("shots"), "on");
            shotsTotal += integer(line.path("shots"), "total");
            dribblesSucceeded += integer(line.path("dribbles"), "success");
            dribblesAttempted += integer(line.path("dribbles"), "attempts");
            duelsWon += integer(line.path("duels"), "won");
            duelsTotal += integer(line.path("duels"), "total");
        }

        if (minutes == 0) {
            throw new ApiFootballException("Aucune minute jouée par ce joueur sur la saison "
                    + season + " : impossible de calculer les statistiques par 90 minutes.");
        }

        JsonNode best = bestStatistics(statistics);
        JsonNode player = entry.path("player");

        PlayerSummary summary = new PlayerSummary(
                player.path("id").asText(playerId),
                text(player, "name"),
                best == null ? null : text(best.path("team"), "name"),
                best == null ? null : text(best.path("games"), "position"),
                player.hasNonNull("age") ? player.path("age").asInt() : null,
                text(player, "nationality"),
                text(player, "photo"));

        PlayerStatistics aggregated = PlayerStatistics.from(
                appearances,
                minutes,
                goals,
                shotsOnTarget,
                shotsTotal,
                dribblesSucceeded,
                dribblesAttempted,
                duelsWon,
                duelsTotal,
                best == null ? null : text(best.path("league"), "name"));

        return new PlayerStatisticsData(summary, aggregated, season);
    }

    private JsonNode get(String pathAndQuery) {
        if (!properties.configured()) {
            throw new ApiFootballException(
                    "Clé API_FOOTBALL_KEY absente : impossible d'interroger API-Football.");
        }

        HttpRequest request = HttpRequest.newBuilder(
                        URI.create(properties.baseUrl() + pathAndQuery))
                .header("x-apisports-key", properties.key())
                .header("Accept", "application/json")
                .timeout(properties.timeout())
                .GET()
                .build();

        HttpResponse<String> response;

        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new ApiFootballException("Appel API-Football interrompu.");
        } catch (IOException error) {
            throw new ApiFootballException("API-Football injoignable : " + error.getMessage());
        }

        if (response.statusCode() == 401 || response.statusCode() == 403) {
            throw new ApiFootballException(
                    "Clé API-Football refusée (HTTP " + response.statusCode() + ").");
        }

        if (response.statusCode() == 429) {
            throw new ApiFootballException(
                    "Quota API-Football atteint (100 requêtes par jour ou 10 par minute).");
        }

        if (response.statusCode() / 100 != 2) {
            throw new ApiFootballException(
                    "API-Football a répondu HTTP " + response.statusCode() + ".");
        }

        JsonNode root;

        try {
            root = MAPPER.readTree(response.body());
        } catch (RuntimeException error) {
            throw new ApiFootballException("Réponse API-Football illisible.");
        }

        JsonNode errors = root.path("errors");

        if (errors.size() > 0) {
            String detail = errors.toString();

            if (detail.toLowerCase().contains("season")) {
                detail += " (saisons du plan gratuit : " + ApiFootballProperties.FREE_PLAN_SEASONS
                        + ")";
            }

            throw new ApiFootballException("API-Football : " + detail);
        }

        return root;
    }

    private static PlayerSummary toSummary(JsonNode item) {
        JsonNode player = item.path("player");
        JsonNode best = bestStatistics(item.path("statistics"));

        return new PlayerSummary(
                player.path("id").asText(),
                text(player, "name"),
                best == null ? null : text(best.path("team"), "name"),
                best == null ? null : text(best.path("games"), "position"),
                player.hasNonNull("age") ? player.path("age").asInt() : null,
                text(player, "nationality"),
                text(player, "photo"));
    }

    private static JsonNode bestStatistics(JsonNode statistics) {
        JsonNode best = null;
        int bestMinutes = -1;

        if (!statistics.isArray()) {
            return null;
        }

        for (JsonNode line : statistics) {
            int minutes = integer(line.path("games"), "minutes");

            if (minutes > bestMinutes) {
                best = line;
                bestMinutes = minutes;
            }
        }

        return best;
    }

    private static int appearances(JsonNode games) {
        int value = integer(games, "appearences");

        return value > 0 ? value : integer(games, "appearances");
    }

    private static int integer(JsonNode node, String field) {
        return node.path(field).asInt(0);
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);

        if (value.isMissingNode() || value.isNull()) {
            return null;
        }

        String text = value.asText();

        return text == null || text.isBlank() ? null : text;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
