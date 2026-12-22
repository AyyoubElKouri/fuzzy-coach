package com.ayyoub.fuzzycoach.web;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
        properties = {
            "fuzzycoach.llm.base-url=",
            "fuzzycoach.llm.api-key=",
            "fuzzycoach.llm.model=",
            "fuzzycoach.ollama.url=http://127.0.0.1:1",
            "fuzzycoach.ollama.timeout=1s",
            "fuzzycoach.api-football.key="
        })
@AutoConfigureMockMvc
class ExplainControllerTests {

    private static final String REQUEST = """
            {
              "player": "Kylian Mbappé",
              "score": 54.3,
              "characteristics": [
                {
                  "name": "finition",
                  "value": 96.25,
                  "degrees": {"faible": 0.0, "moyen": 0.0, "fort": 1.0}
                },
                {
                  "name": "physique",
                  "value": 33.14,
                  "degrees": {"faible": 0.67, "moyen": 0.33, "fort": 0.0}
                }
              ],
              "rules": [
                {"characteristic": "finition", "term": "fort", "degree": 1.0},
                {"characteristic": "physique", "term": "faible", "degree": 0.67}
              ]
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void returnsRuleBasedExplanationWhenOllamaIsDown() throws Exception {
        mockMvc.perform(post("/api/explain")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REQUEST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("regles"))
                .andExpect(jsonPath("$.explanation").isNotEmpty())
                .andExpect(jsonPath("$.explanation", containsString("Score global")))
                .andExpect(jsonPath("$.explanation", containsString("Points forts")))
                .andExpect(jsonPath("$.explanation", containsString("Conseil")));
    }

    @Test
    void rejectsAnOutOfRangeScore() throws Exception {
        mockMvc.perform(post("/api/explain")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REQUEST.replace("\"score\": 54.3", "\"score\": 150")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(containsString("entre 0 et 100")));
    }

    @Test
    void allowsTheBrowserOrigin() throws Exception {
        mockMvc.perform(post("/api/explain")
                        .header("Origin", "http://localhost:3001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REQUEST))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3001"));
    }
}
