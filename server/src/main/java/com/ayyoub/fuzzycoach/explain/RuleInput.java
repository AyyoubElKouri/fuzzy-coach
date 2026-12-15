package com.ayyoub.fuzzycoach.explain;

/**
 * One activated rule sent for explanation.
 *
 * @param characteristic antecedent characteristic
 * @param term antecedent term
 * @param degree activation degree between 0 and 1
 */
public record RuleInput(String characteristic, String term, Double degree) {}
