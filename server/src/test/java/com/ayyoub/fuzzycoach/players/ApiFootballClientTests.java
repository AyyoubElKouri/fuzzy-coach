package com.ayyoub.fuzzycoach.players;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

class ApiFootballClientTests {

    private static final String SEARCH_BODY = """
            {
              "errors": [],
              "results": 1,
              "response": [
                {
                  "player": {
                    "id": 123,
                    "name": "Kylian Mbappé",
                    "age": 26,
                    "nationality": "France",
                    "photo": "https://example.test/mbappe.png"
                  },
                  "statistics": [
                    {
                      "team": {"name": "Real Madrid"},
                      "league": {"name": "La Liga"},
                      "games": {"position": "Attacker", "minutes": 900}
                    }
                  ]
                }
              ]
            }
            """;

    private static final String STATISTICS_BODY = """
            {
              "errors": [],
              "response": [
                {
                  "player": {
                    "id": 123,
                    "name": "Kylian Mbappé",
                    "age": 26,
                    "nationality": "France"
                  },
                  "statistics": [
                    {
                      "team": {"name": "Real Madrid"},
                      "league": {"name": "La Liga"},
                      "games": {"appearences": 10, "minutes": 900, "position": "Attacker"},
                      "goals": {"total": 8},
                      "shots": {"total": 40, "on": 20},
                      "dribbles": {"attempts": 50, "success": 30},
                      "duels": {"total": 100, "won": 60}
                    },
                    {
                      "team": {"name": "Real Madrid"},
                      "league": {"name": "Copa"},
                      "games": {"appearences": 2, "minutes": 180, "position": "Attacker"},
                      "goals": {"total": 2},
                      "shots": {"total": 10, "on": 5},
                      "dribbles": {"attempts": 10, "success": 5},
                      "duels": {"total": 20, "won": 10}
                    }
                  ]
                }
              ]
            }
            """;

    @Test
    void mapsSearchResultsAndSendsLeagueSeasonAndKey() throws IOException {
        AtomicReference<String> key = new AtomicReference<>();
        AtomicReference<String> query = new AtomicReference<>();
        HttpServer server = startServer(200, SEARCH_BODY, key, query);

        try {
            ApiFootballClient client = new ApiFootballClient(properties(url(server), "secret-key"));
            List<PlayerSummary> players = client.search("Kylian Mbappé", 140, 2024);

            assertEquals(1, players.size());
            assertEquals("123", players.get(0).id());
            assertEquals("Kylian Mbappé", players.get(0).name());
            assertEquals("Real Madrid", players.get(0).club());
            assertEquals("Attacker", players.get(0).position());
            assertEquals(26, players.get(0).age());
            assertEquals("France", players.get(0).nationality());
            assertEquals("secret-key", key.get());
            assertEquals("search=Kylian%20Mbapp%C3%A9&league=140&season=2024", query.get());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void aggregatesStatisticsAcrossCompetitions() throws IOException {
        HttpServer server = startServer(200, STATISTICS_BODY, new AtomicReference<>());

        try {
            ApiFootballClient client = new ApiFootballClient(properties(url(server), "secret-key"));
            PlayerStatisticsData data = client.statistics("123", 2024);
            PlayerStatistics stats = data.statistics();

            assertEquals(12, stats.appearances());
            assertEquals(1080, stats.minutes());
            assertEquals(10, stats.goals());
            assertEquals(0.83, stats.goalsPer90(), 0.001);
            assertEquals(50.0, stats.shotAccuracy(), 0.001);
            assertEquals(35, stats.dribblesSucceeded());
            assertEquals(60, stats.dribblesAttempted());
            assertEquals(2.92, stats.dribblesPer90(), 0.001);
            assertEquals(58.33, stats.dribbleSuccessRate(), 0.001);
            assertEquals(70, stats.duelsWon());
            assertEquals(120, stats.duelsTotal());
            assertEquals(58.33, stats.duelsWonRate(), 0.001);
            assertEquals("La Liga", stats.league());
            assertEquals("Real Madrid", data.player().club());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void reportsTheQuotaWhenTheApiAnswersTooManyRequests() throws IOException {
        HttpServer server = startServer(429, "{}", new AtomicReference<>());

        try {
            ApiFootballClient client = new ApiFootballClient(properties(url(server), "secret-key"));
            ApiFootballException error = assertThrows(
                    ApiFootballException.class, () -> client.search("Kylian", 140, 2024));

            assertTrue(error.getMessage().contains("Quota"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void reportsApiErrorsAndFreePlanSeasons() throws IOException {
        String body = """
                {
                  "errors": {"season": "Free plans do not have access to this season"},
                  "response": []
                }
                """;
        HttpServer server = startServer(200, body, new AtomicReference<>());

        try {
            ApiFootballClient client = new ApiFootballClient(properties(url(server), "secret-key"));
            ApiFootballException error =
                    assertThrows(ApiFootballException.class, () -> client.statistics("123", 2024));

            assertTrue(error.getMessage().contains("plan gratuit"));
            assertTrue(error.getMessage().contains("2022–2024"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void refusesToCallTheApiWithoutAKey() {
        ApiFootballClient client = new ApiFootballClient(properties("http://127.0.0.1:1", ""));

        ApiFootballException error =
                assertThrows(ApiFootballException.class, () -> client.search("Kylian", 140, 2024));

        assertTrue(error.getMessage().contains("API_FOOTBALL_KEY"));
    }

    @Test
    void rejectsPlayersWithoutPlayedMinutes() throws IOException {
        String body = """
                {
                  "errors": [],
                  "response": [
                    {
                      "player": {"id": 123, "name": "Kylian Mbappé"},
                      "statistics": [
                        {
                          "team": {"name": "Real Madrid"},
                          "league": {"name": "La Liga"},
                          "games": {"minutes": 0, "position": "Attacker"},
                          "goals": {"total": 0},
                          "shots": {"total": 0, "on": 0},
                          "dribbles": {"attempts": 0, "success": 0},
                          "duels": {"total": 0, "won": 0}
                        }
                      ]
                    }
                  ]
                }
                """;
        HttpServer server = startServer(200, body, new AtomicReference<>());

        try {
            ApiFootballClient client = new ApiFootballClient(properties(url(server), "secret-key"));
            ApiFootballException error =
                    assertThrows(ApiFootballException.class, () -> client.statistics("123", 2024));

            assertTrue(error.getMessage().contains("minutes"));
        } finally {
            server.stop(0);
        }
    }

    private static ApiFootballProperties properties(String baseUrl, String key) {
        return new ApiFootballProperties(
                baseUrl,
                key,
                2024,
                Duration.ofSeconds(3),
                Path.of("target", "test-cache.json"),
                Duration.ofDays(7),
                Duration.ofHours(24));
    }

    private static String url(HttpServer server) {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    private static HttpServer startServer(int status, String body, AtomicReference<String> key)
            throws IOException {
        return startServer(status, body, key, new AtomicReference<>());
    }

    private static HttpServer startServer(
            int status, String body, AtomicReference<String> key, AtomicReference<String> query)
            throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/players", exchange -> {
            key.set(exchange.getRequestHeaders().getFirst("x-apisports-key"));
            query.set(exchange.getRequestURI().getRawQuery());

            byte[] payload = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, payload.length);
            exchange.getResponseBody().write(payload);
            exchange.close();
        });
        server.start();

        return server;
    }
}
