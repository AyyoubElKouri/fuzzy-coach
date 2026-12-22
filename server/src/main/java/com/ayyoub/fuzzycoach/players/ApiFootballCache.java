package com.ayyoub.fuzzycoach.players;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;

/**
 * Local JSON cache for API-Football answers.
 *
 * <p>The cache keeps searches and player statistics on disk so the free quota (100 requests per
 * day) is not wasted. Writes are atomic and failures are logged instead of breaking the request.
 */
@Component
public class ApiFootballCache {

    private static final Logger LOG = LoggerFactory.getLogger(ApiFootballCache.class);

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final Path path;

    private final Object lock = new Object();

    /**
     * Creates the cache.
     *
     * @param properties integration properties holding the cache path
     */
    public ApiFootballCache(ApiFootballProperties properties) {
        this.path = properties.cachePath();
    }

    /**
     * Looks up a cached search.
     *
     * @param name searched name
     * @param league API-Football league identifier
     * @param season season
     * @return cached search when present
     */
    public Optional<CachedSearch> search(String name, int league, int season) {
        synchronized (lock) {
            return Optional.ofNullable(read().searches().get(searchKey(name, league, season)));
        }
    }

    /**
     * Stores a search result.
     *
     * @param name searched name
     * @param league API-Football league identifier
     * @param season season
     * @param players players to cache
     */
    public void storeSearch(String name, int league, int season, List<PlayerSummary> players) {
        storeSearch(name, league, season, players, Instant.now().toString());
    }

    /**
     * Stores a search result with an explicit timestamp; used by tests to simulate stale entries.
     *
     * @param name searched name
     * @param league API-Football league identifier
     * @param season season
     * @param players players to cache
     * @param savedAt ISO-8601 instant of the cache write
     */
    void storeSearch(
            String name, int league, int season, List<PlayerSummary> players, String savedAt) {
        update(current -> {
            Map<String, CachedSearch> searches = new LinkedHashMap<>(current.searches());
            searches.put(searchKey(name, league, season), new CachedSearch(savedAt, players));
            return new CacheFile(searches, current.statistics());
        });
    }

    /**
     * Cache key for a search: the same name in two leagues or two seasons stays separate.
     *
     * @param name searched name
     * @param league API-Football league identifier
     * @param season season
     * @return stable cache key
     */
    private static String searchKey(String name, int league, int season) {
        return name.toLowerCase(Locale.ROOT) + "|" + league + "|" + season;
    }

    /**
     * Looks up cached statistics.
     *
     * @param playerId player identifier
     * @param season season
     * @return cached statistics when present
     */
    public Optional<CachedStatistics> statistics(String playerId, int season) {
        synchronized (lock) {
            return Optional.ofNullable(read().statistics().get(key(playerId, season)));
        }
    }

    /**
     * Stores player statistics.
     *
     * @param playerId player identifier
     * @param season season
     * @param player player description
     * @param statistics aggregated statistics
     */
    public void storeStatistics(
            String playerId, int season, PlayerSummary player, PlayerStatistics statistics) {
        storeStatistics(playerId, season, player, statistics, Instant.now().toString());
    }

    /**
     * Stores player statistics with an explicit timestamp, used by tests to simulate stale data.
     *
     * @param playerId player identifier
     * @param season season
     * @param player player description
     * @param statistics aggregated statistics
     * @param savedAt ISO-8601 instant
     */
    void storeStatistics(
            String playerId,
            int season,
            PlayerSummary player,
            PlayerStatistics statistics,
            String savedAt) {
        update(current -> {
            Map<String, CachedStatistics> entries = new LinkedHashMap<>(current.statistics());
            entries.put(
                    key(playerId, season),
                    new CachedStatistics(savedAt, player, statistics, season));
            return new CacheFile(current.searches(), entries);
        });
    }

    private static String key(String playerId, int season) {
        return playerId + "-" + season;
    }

    private void update(UnaryOperator<CacheFile> mutation) {
        synchronized (lock) {
            write(mutation.apply(read()));
        }
    }

    private CacheFile read() {
        if (!Files.exists(path)) {
            return CacheFile.empty();
        }

        try {
            String json = Files.readString(path);

            if (json.isBlank()) {
                return CacheFile.empty();
            }

            CacheFile cache = MAPPER.readValue(json, CacheFile.class);

            return cache == null ? CacheFile.empty() : cache;
        } catch (IOException | RuntimeException error) {
            LOG.warn(
                    "Cache API-Football illisible ({}), cache ignoré : {}",
                    path,
                    error.getMessage());

            return CacheFile.empty();
        }
    }

    private void write(CacheFile cache) {
        try {
            Path absolute = path.toAbsolutePath();
            Path parent = absolute.getParent();

            if (parent != null) {
                Files.createDirectories(parent);
            }

            Path temporary = absolute.resolveSibling(absolute.getFileName() + ".tmp");

            Files.writeString(
                    temporary, MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(cache));

            try {
                Files.move(
                        temporary,
                        absolute,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, absolute, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException error) {
            LOG.warn(
                    "Impossible d'écrire le cache API-Football ({}): {}", path, error.getMessage());
        }
    }
}
