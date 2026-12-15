package com.ayyoub.fuzzycoach.web;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Result of an evaluation.
 *
 * @param scoreStriker defuzzified value of the {@code score_striker} output, between 0 and 100
 */
public record EvaluationResponse(
        @JsonProperty("score_striker") double scoreStriker) {}
