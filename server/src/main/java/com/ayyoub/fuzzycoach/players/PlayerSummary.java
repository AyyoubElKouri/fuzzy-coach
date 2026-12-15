package com.ayyoub.fuzzycoach.players;

/**
 * Lightweight player description returned by a search.
 *
 * @param id provider identifier; demo players use readable slugs such as {@code lucas-moreau}
 * @param name full name
 * @param club current or most used club
 * @param position playing position
 * @param age age in years, or {@code null} when unknown
 * @param nationality nationality, or {@code null} when unknown
 * @param photo photo URL, or {@code null} when unknown
 */
public record PlayerSummary(
        String id,
        String name,
        String club,
        String position,
        Integer age,
        String nationality,
        String photo) {}
