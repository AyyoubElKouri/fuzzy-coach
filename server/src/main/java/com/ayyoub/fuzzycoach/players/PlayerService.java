package com.ayyoub.fuzzycoach.players;

import com.ayyoub.fuzzycoach.stats.ComputedCharacteristic;
import com.ayyoub.fuzzycoach.stats.NormalizedStats;
import com.ayyoub.fuzzycoach.stats.StatsNormalizer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Orchestrates player search and characteristic computation.
 *
 * <p>The flow is always: API-Football (backend only) → local cache → demo players. The API is only
 * called when the key is configured, and every failure produces a clear message instead of a
 * broken screen.
 */
@Service
public class PlayerService {

    private static final Logger LOG = LoggerFactory.getLogger(PlayerService.class);

    private static final int MIN_SEARCH_LENGTH = 3;

    private final ApiFootballProperties properties;

    private final FootballDataProvider provider;

    private final ApiFootballCache cache;

    private final StatsNormalizer normalizer;

    private final DemoPlayers demoPlayers;

    /**
     * Creates the service.
     *
     * @param properties integration properties
     * @param provider real data provider
     * @param cache local cache
     * @param normalizer raw statistics normalizer
     * @param demoPlayers illustrative fallback
     */
    public PlayerService(
            ApiFootballProperties properties,
            FootballDataProvider provider,
            ApiFootballCache cache,
            StatsNormalizer normalizer,
            DemoPlayers demoPlayers) {
        this.properties = properties;
        this.provider = provider;
        this.cache = cache;
        this.normalizer = normalizer;
        this.demoPlayers = demoPlayers;
    }

    /**
     * Searches a player by name inside a league, falling back to the cache then to demo players.
     *
     * <p>API-Football requires a league and a season with the search field, so each search costs
     * exactly one API request.
     *
     * @param rawName searched name
     * @param rawLeague API-Football league identifier, or {@code null} to use La Liga
     * @return matching players and the data source
     */
    public PlayerSearchResult search(String rawName, Integer rawLeague) {
        String name = rawName == null ? "" : rawName.trim();

        if (name.length() < MIN_SEARCH_LENGTH) {
            throw new IllegalArgumentException(
                    "Le nom recherché doit contenir au moins 3 caractères");
        }

        int league = rawLeague == null ? Leagues.DEFAULT_ID : rawLeague;

        if (league <= 0) {
            throw new IllegalArgumentException(
                    "L'identifiant de ligue doit être un nombre positif");
        }

        int season = properties.season();

        Optional<CachedSearch> cached = cache.search(name, league, season);

        if (cached.isPresent() && isFresh(cached.get().savedAt(), properties.searchTtl())) {
            return new PlayerSearchResult(
                    "cache",
                    "Résultats issus du cache local (" + Leagues.nameOf(league) + ", saison "
                            + season + ").",
                    cached.get().players());
        }

        if (!properties.configured()) {
            return fallbackSearch(name, league, season, "Clé API_FOOTBALL_KEY absente");
        }

        try {
            List<PlayerSummary> players = provider.search(name, league, season);
            cache.storeSearch(name, league, season, players);

            String message = players.isEmpty()
                    ? "Aucun joueur trouvé via API-Football pour « " + name + " » ("
                            + Leagues.nameOf(league) + ", saison " + season + ")."
                    : "Résultats API-Football (" + Leagues.nameOf(league) + ", saison " + season
                            + ").";

            return new PlayerSearchResult("api-football", message, players);
        } catch (ApiFootballException failure) {
            LOG.warn("Recherche API-Football indisponible : {}", failure.getMessage());

            return fallbackSearch(name, league, season, failure.getMessage());
        }
    }

    /**
     * Loads a player's characteristics, falling back to the cache then to demo players.
     *
     * @param rawId player identifier, either an API-Football id or a demo slug
     * @return characteristics and the data source
     */
    public PlayerCharacteristicsResult characteristics(String rawId) {
        String id = rawId == null ? "" : rawId.trim();

        if (id.isEmpty()) {
            throw new IllegalArgumentException("L'identifiant du joueur est requis");
        }

        Optional<DemoPlayer> demo = demoPlayers.find(id);

        if (demo.isPresent()) {
            return demoResult(demo.get());
        }

        if (!id.matches("\\d+")) {
            throw new PlayerDataUnavailableException("Joueur inconnu : « " + id
                    + " ». Choisissez un joueur de démonstration ou recherchez un joueur réel.");
        }

        int season = properties.season();
        Optional<CachedStatistics> cached = cache.statistics(id, season);

        if (cached.isPresent() && isFresh(cached.get().savedAt(), properties.statisticsTtl())) {
            return computedResult(
                    cached.get().player(),
                    cached.get().statistics(),
                    season,
                    "cache",
                    "Caractéristiques calculées depuis le cache local (saison " + season + ").");
        }

        if (properties.configured()) {
            try {
                PlayerStatisticsData data = provider.statistics(id, season);
                cache.storeStatistics(id, season, data.player(), data.statistics());

                return computedResult(
                        data.player(),
                        data.statistics(),
                        season,
                        "api-football",
                        "Statistiques API-Football (saison " + season
                                + ") agrégées puis normalisées.");
            } catch (ApiFootballException failure) {
                LOG.warn(
                        "Statistiques API-Football indisponibles pour {} : {}",
                        id,
                        failure.getMessage());

                if (cached.isPresent()) {
                    return computedResult(
                            cached.get().player(),
                            cached.get().statistics(),
                            season,
                            "cache",
                            failure.getMessage() + " Caractéristiques issues du cache local.");
                }

                throw new PlayerDataUnavailableException(
                        failure.getMessage()
                                + " Aucune donnée en cache pour ce joueur. Réessayez plus tard ou choisissez un joueur de démonstration.");
            }
        }

        if (cached.isPresent()) {
            return computedResult(
                    cached.get().player(),
                    cached.get().statistics(),
                    season,
                    "cache",
                    "Clé API_FOOTBALL_KEY absente : caractéristiques issues du cache local.");
        }

        throw new PlayerDataUnavailableException(
                "Clé API_FOOTBALL_KEY absente et aucune donnée en cache pour ce joueur. Choisissez un joueur de démonstration ou configurez la clé API.");
    }

    private PlayerSearchResult fallbackSearch(String name, int league, int season, String reason) {
        String detail = reason.endsWith(".") ? reason : reason + ".";
        Optional<CachedSearch> cached = cache.search(name, league, season);

        if (cached.isPresent() && !cached.get().players().isEmpty()) {
            return new PlayerSearchResult(
                    "cache",
                    detail + " Résultats issus du cache local.",
                    cached.get().players());
        }

        return new PlayerSearchResult(
                "demo",
                detail + " Joueurs de démonstration affichés (notes illustratives).",
                demoPlayers.search(name));
    }

    private PlayerCharacteristicsResult demoResult(DemoPlayer demo) {
        List<CharacteristicView> characteristics = new ArrayList<>();

        demo.characteristics()
                .forEach((name, value) -> characteristics.add(new CharacteristicView(
                        name,
                        value.doubleValue(),
                        "Notes illustratives",
                        "Note fictive de démonstration : aucune statistique réelle utilisée.",
                        true)));

        return new PlayerCharacteristicsResult(
                "demo",
                demoPlayers.disclaimer(),
                null,
                demoPlayers.summary(demo),
                null,
                characteristics);
    }

    private PlayerCharacteristicsResult computedResult(
            PlayerSummary player,
            PlayerStatistics statistics,
            int season,
            String source,
            String message) {
        NormalizedStats normalized = normalizer.normalize(statistics.toRawStats());
        List<CharacteristicView> characteristics = new ArrayList<>();

        for (ComputedCharacteristic computed : normalized.characteristics()) {
            characteristics.add(new CharacteristicView(
                    computed.name(),
                    computed.value(),
                    computed.formula(),
                    computed.calculation(),
                    false));
        }

        for (String manual : normalized.manualCharacteristics()) {
            characteristics.add(new CharacteristicView(
                    manual,
                    null,
                    "Curseur manuel",
                    "Non calculable depuis les statistiques brutes : à régler manuellement.",
                    true));
        }

        return new PlayerCharacteristicsResult(
                source, message, season, player, statistics, characteristics);
    }

    private static boolean isFresh(String savedAt, Duration ttl) {
        try {
            return Instant.parse(savedAt).plus(ttl).isAfter(Instant.now());
        } catch (DateTimeParseException error) {
            return false;
        }
    }
}
