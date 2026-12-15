package com.ayyoub.fuzzycoach.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@SpringBootTest(properties = "fuzzycoach.api-football.key=")
@AutoConfigureMockMvc
class PlayerControllerTests {

    private static final Path CACHE_PATH = Path.of(
            System.getProperty("java.io.tmpdir"), "fuzzycoach-test-" + UUID.randomUUID() + ".json");

    @Autowired
    private MockMvc mockMvc;

    @DynamicPropertySource
    static void cachePath(DynamicPropertyRegistry registry) {
        registry.add("fuzzycoach.api-football.cache-path", CACHE_PATH::toString);
    }

    @AfterAll
    static void deleteCache() throws IOException {
        Files.deleteIfExists(CACHE_PATH);
    }

    @Test
    void searchesDemoPlayersWithoutAnApiKey() throws Exception {
        mockMvc.perform(get("/api/players/search").param("name", "lucas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("demo"))
                .andExpect(jsonPath("$.players.length()").value(1))
                .andExpect(jsonPath("$.players[0].name").value("Lucas Moreau"))
                .andExpect(jsonPath("$.players[0].club").value("FC Horizon"))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void acceptsAnExplicitLeagueOnSearch() throws Exception {
        mockMvc.perform(get("/api/players/search").param("name", "lucas").param("league", "39"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("demo"));
    }

    @Test
    void listsTheFixedLeaguesWithoutCallingTheApi() throws Exception {
        mockMvc.perform(get("/api/leagues"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[0].id").value(39))
                .andExpect(jsonPath("$[0].name").value("Premier League"))
                .andExpect(jsonPath("$[1].id").value(140))
                .andExpect(jsonPath("$[1].name").value("La Liga"))
                .andExpect(jsonPath("$[2].id").value(135))
                .andExpect(jsonPath("$[2].name").value("Serie A"))
                .andExpect(jsonPath("$[3].id").value(78))
                .andExpect(jsonPath("$[3].name").value("Bundesliga"))
                .andExpect(jsonPath("$[4].id").value(61))
                .andExpect(jsonPath("$[4].name").value("Ligue 1"));
    }

    @Test
    void rejectsNonPositiveLeagueIdentifiers() throws Exception {
        mockMvc.perform(get("/api/players/search").param("name", "lucas").param("league", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isNotEmpty());
    }

    @Test
    void rejectsTooShortSearchNames() throws Exception {
        mockMvc.perform(get("/api/players/search").param("name", "ab"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isNotEmpty());
    }

    @Test
    void returnsIllustrativeDemoCharacteristics() throws Exception {
        mockMvc.perform(get("/api/players/lucas-moreau/characteristics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("demo"))
                .andExpect(jsonPath("$.season").isEmpty())
                .andExpect(jsonPath("$.characteristics.length()").value(6))
                .andExpect(jsonPath("$.characteristics[0].name").value("vitesse"))
                .andExpect(jsonPath("$.characteristics[0].manual").value(true))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void reportsUnavailableRealPlayerAsServiceUnavailable() throws Exception {
        mockMvc.perform(get("/api/players/999999/characteristics"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error").isNotEmpty());
    }

    @Test
    void allowsTheNextJsOriginOnPlayerRoutes() throws Exception {
        mockMvc.perform(get("/api/players/search")
                        .param("name", "lucas")
                        .header("Origin", "http://localhost:3001"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3001"));
    }
}
