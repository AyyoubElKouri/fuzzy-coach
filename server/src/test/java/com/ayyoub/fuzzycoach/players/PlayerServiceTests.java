package com.ayyoub.fuzzycoach.players;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ayyoub.fuzzycoach.stats.StatsNormalizer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

class PlayerServiceTests {

    private static final PlayerSummary SUMMARY = new PlayerSummary(
            "123", "Kylian Mbappé", "Real Madrid", "Attacker", 26, "France", null);

    private static final PlayerStatistics STATISTICS =
            PlayerStatistics.from(10, 900, 4, 40, 100, 28, 40, 21, 40, "Ligue 1");

    @TempDir
    Path directory;

    @Test
    void searchWithoutKeyFallsBackToDemoPlayers() {
        PlayerService service = service(properties(""), new FailingProvider("Quota atteint"));

        PlayerSearchResult result = service.search("lucas", null);

        assertEquals("demo", result.source());
        assertEquals(1, result.players().size());
        assertEquals("Lucas Moreau", result.players().get(0).name());
        assertTrue(result.message().contains("API_FOOTBALL_KEY"));
        assertTrue(result.message().contains("démonstration"));
    }

    @Test
    void searchUsesTheCacheWhenTheApiFails() {
        ApiFootballProperties properties = properties("secret-key");
        PlayerSummary player = new PlayerSummary(
                "123", "Kylian Mbappé", "Real Madrid", "Attacker", 26, "France", null);
        new ApiFootballCache(properties)
                .storeSearch(
                        "kylian",
                        140,
                        2024,
                        List.of(player),
                        Instant.now().minus(Duration.ofDays(30)).toString());

        PlayerService service =
                service(properties, new FailingProvider("Quota API-Football atteint"));

        PlayerSearchResult result = service.search("Kylian", 140);

        assertEquals("cache", result.source());
        assertEquals(List.of(player), result.players());
        assertTrue(result.message().contains("cache"));
    }

    @Test
    void searchUsesAFreshCacheEntryWithoutCallingTheApi() {
        ApiFootballProperties properties = properties("secret-key");
        PlayerSummary player = new PlayerSummary(
                "123", "Kylian Mbappé", "Real Madrid", "Attacker", 26, "France", null);
        new ApiFootballCache(properties).storeSearch("kylian", 140, 2024, List.of(player));

        CapturingProvider provider = new CapturingProvider();
        PlayerService service = service(properties, provider);

        PlayerSearchResult result = service.search("Kylian", 140);

        assertEquals("cache", result.source());
        assertEquals(List.of(player), result.players());
        assertEquals(0, provider.searchCalls);
    }

    @Test
    void searchUsesLaLigaByDefaultWithOneRequest() {
        CapturingProvider provider = new CapturingProvider();
        PlayerService service = service(properties("secret-key"), provider);

        PlayerSearchResult result = service.search("Kylian", null);

        assertEquals("api-football", result.source());
        assertEquals(1, provider.searchCalls);
        assertEquals(Leagues.DEFAULT_ID, provider.lastLeague);
        assertEquals(2024, provider.lastSeason);
        assertTrue(result.message().contains("La Liga"));
    }

    @Test
    void searchForwardsTheRequestedLeague() {
        CapturingProvider provider = new CapturingProvider();
        PlayerService service = service(properties("secret-key"), provider);

        PlayerSearchResult result = service.search("Kylian", 61);

        assertEquals("api-football", result.source());
        assertEquals(61, provider.lastLeague);
        assertTrue(result.message().contains("Ligue 1"));
    }

    @Test
    void demoPlayersExposeIllustrativeCharacteristics() {
        PlayerService service = service(properties(""), new FailingProvider("jamais appelé"));

        PlayerCharacteristicsResult result = service.characteristics("lucas-moreau");

        assertEquals("demo", result.source());
        assertEquals(6, result.characteristics().size());
        assertEquals("vitesse", result.characteristics().get(0).name());
        assertEquals(88.0, result.characteristics().get(0).value());
        assertTrue(result.characteristics().stream().allMatch(CharacteristicView::manual));
        assertEquals(
                91.0,
                result.characteristics().stream()
                        .filter(characteristic -> characteristic.name().equals("finition"))
                        .findFirst()
                        .orElseThrow()
                        .value());
        assertNull(result.statistics());
        assertTrue(result.message().contains("Notes illustratives"));
    }

    @Test
    void computesCharacteristicsFromRealStatistics() {
        PlayerService service = service(properties("secret-key"), new SuccessfulProvider());

        PlayerCharacteristicsResult result = service.characteristics("123");

        assertEquals("api-football", result.source());
        assertEquals(2024, result.season());
        assertEquals(6, result.characteristics().size());
        assertEquals(STATISTICS, result.statistics());

        CharacteristicView finishing = characteristic(result, "finition");
        CharacteristicView dribbling = characteristic(result, "dribble");
        CharacteristicView physicality = characteristic(result, "physique");
        CharacteristicView speed = characteristic(result, "vitesse");

        assertEquals(50.0, finishing.value(), 0.01);
        assertEquals(70.0, dribbling.value(), 0.01);
        assertEquals(50.0, physicality.value(), 0.01);
        assertTrue(finishing.calculation().contains("buts/90"));
        assertNull(speed.value());
        assertTrue(speed.manual());
    }

    @Test
    void usesFreshCacheBeforeCallingTheApi() {
        ApiFootballProperties properties = properties("secret-key");
        new ApiFootballCache(properties).storeStatistics("123", 2024, SUMMARY, STATISTICS);

        CountingProvider provider = new CountingProvider();
        PlayerService service = service(properties, provider);

        PlayerCharacteristicsResult result = service.characteristics("123");

        assertEquals("cache", result.source());
        assertEquals(0, provider.statisticsCalls);
    }

    @Test
    void fallsBackToStaleCacheWhenTheApiFails() {
        ApiFootballProperties properties = properties("secret-key");
        new ApiFootballCache(properties)
                .storeStatistics(
                        "123",
                        2024,
                        SUMMARY,
                        STATISTICS,
                        Instant.now().minus(Duration.ofDays(2)).toString());

        PlayerService service =
                service(properties, new FailingProvider("Quota API-Football atteint"));

        PlayerCharacteristicsResult result = service.characteristics("123");

        assertEquals("cache", result.source());
        assertTrue(result.message().contains("Quota"));
        assertTrue(result.message().contains("cache"));
    }

    @Test
    void unknownNumericPlayerWithoutKeyIsUnavailable() {
        PlayerService service = service(properties(""), new FailingProvider("jamais appelé"));

        PlayerDataUnavailableException error = assertThrows(
                PlayerDataUnavailableException.class, () -> service.characteristics("999999"));

        assertTrue(error.getMessage().contains("cache"));
        assertTrue(error.getMessage().contains("démonstration"));
    }

    @Test
    void rejectsTooShortSearch() {
        PlayerService service = service(properties(""), new FailingProvider("jamais appelé"));

        IllegalArgumentException error =
                assertThrows(IllegalArgumentException.class, () -> service.search("ab", null));

        assertTrue(error.getMessage().contains("3 caractères"));
    }

    private static CharacteristicView characteristic(
            PlayerCharacteristicsResult result, String name) {
        return result.characteristics().stream()
                .filter(characteristic -> characteristic.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Caractéristique absente : " + name));
    }

    private PlayerService service(ApiFootballProperties properties, FootballDataProvider provider) {
        return new PlayerService(
                properties,
                provider,
                new ApiFootballCache(properties),
                new StatsNormalizer(),
                new DemoPlayers());
    }

    private ApiFootballProperties properties(String key) {
        return new ApiFootballProperties(
                "https://example.test",
                key,
                2024,
                Duration.ofSeconds(1),
                directory.resolve("cache.json"),
                Duration.ofDays(7),
                Duration.ofHours(24));
    }

    private static final class FailingProvider implements FootballDataProvider {

        private final String message;

        private FailingProvider(String message) {
            this.message = message;
        }

        @Override
        public List<PlayerSummary> search(String name, int league, int season) {
            throw new ApiFootballException(message);
        }

        @Override
        public PlayerStatisticsData statistics(String playerId, int season) {
            throw new ApiFootballException(message);
        }
    }

    private static final class SuccessfulProvider implements FootballDataProvider {

        @Override
        public List<PlayerSummary> search(String name, int league, int season) {
            return List.of(SUMMARY);
        }

        @Override
        public PlayerStatisticsData statistics(String playerId, int season) {
            return new PlayerStatisticsData(SUMMARY, STATISTICS, season);
        }
    }

    private static final class CountingProvider implements FootballDataProvider {

        private int statisticsCalls;

        @Override
        public List<PlayerSummary> search(String name, int league, int season) {
            return List.of(SUMMARY);
        }

        @Override
        public PlayerStatisticsData statistics(String playerId, int season) {
            statisticsCalls++;
            return new PlayerStatisticsData(SUMMARY, STATISTICS, season);
        }
    }

    private static final class CapturingProvider implements FootballDataProvider {

        private int searchCalls;

        private int lastLeague;

        private int lastSeason;

        @Override
        public List<PlayerSummary> search(String name, int league, int season) {
            searchCalls++;
            lastLeague = league;
            lastSeason = season;
            return List.of(SUMMARY);
        }

        @Override
        public PlayerStatisticsData statistics(String playerId, int season) {
            return new PlayerStatisticsData(SUMMARY, STATISTICS, season);
        }
    }
}
