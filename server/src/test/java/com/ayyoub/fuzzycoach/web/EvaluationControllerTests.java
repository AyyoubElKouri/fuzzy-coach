package com.ayyoub.fuzzycoach.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@WebMvcTest(EvaluationController.class)
class EvaluationControllerTests {

    private static final String ENGINE = engine();

    @Autowired
    private MockMvc mockMvc;

    @Test
    void evaluatesStrikerScore() throws Exception {
        String body = """
                {"engine": %s, "values": {"vitesse": 50, "finition": 50, "physique": 50, "dribble": 50}}
                """.formatted(ENGINE);

        mockMvc.perform(post("/api/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score_striker").value(50.0));
    }

    @Test
    void rejectsMissingValues() throws Exception {
        String body = """
                {"engine": %s, "values": {}}
                """.formatted(ENGINE);

        mockMvc.perform(post("/api/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isNotEmpty());
    }

    @Test
    void rejectsDuplicateCharacteristicNames() throws Exception {
        String duplicate = ENGINE.replace("\"name\": \"dribble\"", "\"name\": \"vitesse\"");
        String body = """
                {"engine": %s, "values": {"vitesse": 50}}
                """.formatted(duplicate);

        mockMvc.perform(post("/api/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isNotEmpty());
    }

    @Test
    void allowsTheNextJsOrigin() throws Exception {
        mockMvc.perform(options("/api/evaluate")
                        .header("Origin", "http://localhost:3000")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
    }

    private static String engine() {
        try {
            return new ClassPathResource("engines/striker.json")
                    .getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException error) {
            throw new IllegalStateException("Cannot read the example engine", error);
        }
    }
}
