package com.ayyoub.fuzzycoach.players;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;
import java.time.Duration;

/**
 * Configuration of the backend-only API-Football integration.
 *
 * <p>The API key is never stored in the code or in the repository: it is read from the
 * {@code API_FOOTBALL_KEY} environment variable.
 *
 * @param baseUrl API root, without a trailing slash
 * @param key API key, empty when the environment variable is missing
 * @param season season requested from the API, limited by the subscription plan
 * @param timeout HTTP timeout
 * @param cachePath local JSON cache file
 * @param searchTtl freshness window of cached searches
 * @param statisticsTtl freshness window of cached player statistics
 */
@ConfigurationProperties(prefix = "fuzzycoach.api-football")
public record ApiFootballProperties(
        String baseUrl,
        String key,
        int season,
        Duration timeout,
        Path cachePath,
        Duration searchTtl,
        Duration statisticsTtl) {

    /**
     * Seasons currently open to the free plan, verified in December 2026.
     *
     * <p>The free plan includes all endpoints but restricts history: the API accepts 2022 to 2024.
     * A paid plan unlocks the current season. Override the season with {@code API_FOOTBALL_SEASON}.
     */
    public static final String FREE_PLAN_SEASONS = "2022–2024";

    /** Season used when none is configured; the last season allowed by the free plan. */
    public static final int DEFAULT_SEASON = 2024;

    public ApiFootballProperties {
        baseUrl = baseUrl == null || baseUrl.isBlank()
                ? "https://v3.football.api-sports.io"
                : baseUrl.replaceAll("/+$", "");
        key = key == null ? "" : key.trim();
        season = season > 0 ? season : DEFAULT_SEASON;
        timeout = timeout == null ? Duration.ofSeconds(10) : timeout;
        cachePath = cachePath == null ? Path.of("data", "api-football-cache.json") : cachePath;
        searchTtl = searchTtl == null ? Duration.ofDays(7) : searchTtl;
        statisticsTtl = statisticsTtl == null ? Duration.ofHours(24) : statisticsTtl;
    }

    /**
     * Tells whether an API key is available.
     *
     * @return {@code true} when a non-blank key was supplied
     */
    public boolean configured() {
        return !key.isBlank();
    }
}
