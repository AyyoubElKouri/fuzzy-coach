package com.ayyoub.fuzzycoach.web;

import com.ayyoub.fuzzycoach.explain.ExplainRequest;
import com.ayyoub.fuzzycoach.explain.ExplainResponse;
import com.ayyoub.fuzzycoach.explain.ExplanationService;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Explains an already computed striker score.
 *
 * <p>The fuzzy engine is never called here: the client sends the score, the characteristics and the
 * activated rules. The local LLM only writes the explanation.
 */
@RestController
@RequestMapping("/api/explain")
public class ExplainController {

    private final ExplanationService explanationService;

    /**
     * Creates the controller.
     *
     * @param explanationService LLM and rule-based explanations
     */
    public ExplainController(ExplanationService explanationService) {
        this.explanationService = explanationService;
    }

    /**
     * Produces a French explanation of the supplied score.
     *
     * @param request score, characteristics and activated rules
     * @return the model answer, or the deterministic rule-based fallback
     */
    @PostMapping
    public ExplainResponse explain(@RequestBody ExplainRequest request) {
        return explanationService.explain(request);
    }
}
