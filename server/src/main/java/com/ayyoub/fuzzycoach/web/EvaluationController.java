package com.ayyoub.fuzzycoach.web;

import com.ayyoub.fuzzycoach.fuzzylogic.FuzzyLogicEngine;
import com.ayyoub.fuzzycoach.fuzzylogic.io.FuzzyEngineLoader;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

/**
 * Exposes the fuzzy engine through a small HTTP API.
 */
@RestController
@RequestMapping("/api")
public class EvaluationController {

    private static final String OUTPUT = "score_striker";

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    /**
     * Evaluates a player from an engine configuration and the characteristic values.
     *
     * @param request engine configuration and input values
     * @return the defuzzified {@code score_striker}
     */
    @PostMapping("/evaluate")
    public EvaluationResponse evaluate(@RequestBody EvaluationRequest request) {
        Map<String, Object> definition = request.engine();

        if (definition == null || definition.isEmpty()) {
            throw new IllegalArgumentException("La configuration du moteur est requise");
        }

        Map<String, Double> values = request.values();

        if (values == null || values.isEmpty()) {
            throw new IllegalArgumentException("Les valeurs des caractéristiques sont requises");
        }

        FuzzyLogicEngine engine = FuzzyEngineLoader.load(MAPPER.writeValueAsString(definition));

        values.forEach(engine::setVariable);
        engine.evaluate();

        return new EvaluationResponse(engine.output(OUTPUT));
    }
}
