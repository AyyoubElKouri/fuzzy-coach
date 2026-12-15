package com.ayyoub.fuzzycoach.players;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

class ApiFootballCacheTests {

    @TempDir
    Path directory;

    @Test
    void persistsSearchesAcrossInstances() {
        PlayerSummary player = new PlayerSummary(
                "123", "Kylian Mbappé", "Real Madrid", "Attacker", 26, "France", null);
        ApiFootballProperties properties = properties();

        new ApiFootballCache(properties).storeSearch("kylian", 140, 2024, List.of(player));

        List<PlayerSummary> cached = new ApiFootballCache(properties)
                .search("kylian", 140, 2024)
                .orElseThrow()
                .players();

        assertEquals(List.of(player), cached);
    }

    @Test
    void keepsSearchesSeparatePerLeagueAndSeason() {
        PlayerSummary player = new PlayerSummary(
                "123", "Kylian Mbappé", "Real Madrid", "Attacker", 26, "France", null);
        ApiFootballProperties properties = properties();
        ApiFootballCache cache = new ApiFootballCache(properties);

        cache.storeSearch("kylian", 140, 2024, List.of(player));

        assertTrue(cache.search("kylian", 39, 2024).isEmpty());
        assertTrue(cache.search("kylian", 140, 2023).isEmpty());
        assertTrue(cache.search("kylian", 140, 2024).isPresent());
    }

    @Test
    void persistsStatisticsAcrossInstances() {
        PlayerSummary player = new PlayerSummary(
                "123", "Kylian Mbappé", "Real Madrid", "Attacker", 26, "France", null);
        PlayerStatistics statistics =
                PlayerStatistics.from(10, 900, 8, 20, 40, 30, 50, 60, 100, "La Liga");
        ApiFootballProperties properties = properties();

        new ApiFootballCache(properties).storeStatistics("123", 2024, player, statistics);

        CachedStatistics cached =
                new ApiFootballCache(properties).statistics("123", 2024).orElseThrow();

        assertEquals(player, cached.player());
        assertEquals(2024, cached.season());
        assertEquals(statistics, cached.statistics());
        assertTrue(!cached.savedAt().isBlank());
    }

    @Test
    void ignoresACorruptCacheFile() throws IOException {
        ApiFootballProperties properties = properties();
        Files.writeString(properties.cachePath(), "{not valid json");

        assertTrue(new ApiFootballCache(properties).search("kylian", 140, 2024).isEmpty());
        assertTrue(new ApiFootballCache(properties).statistics("123", 2024).isEmpty());
    }

    private ApiFootballProperties properties() {
        return new ApiFootballProperties(
                "https://example.test",
                "secret",
                2024,
                Duration.ofSeconds(1),
                directory.resolve("cache.json"),
                Duration.ofDays(7),
                Duration.ofHours(24));
    }
}
