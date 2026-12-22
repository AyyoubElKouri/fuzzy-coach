package com.ayyoub.fuzzycoach.players;

import java.util.List;
import java.util.Optional;

/**
 * Fixed list of leagues offered by the application.
 *
 * <p>No API call is made to build this list: it saves the free quota and keeps the UI stable.
 */
public final class Leagues {

    /** La Liga, used when the search request does not specify a league. */
    public static final int DEFAULT_ID = 140;

    /** Leagues displayed by {@code GET /api/leagues}, in display order. */
    public static final List<League> ALL = List.of(
            new League(39, "Premier League"),
            new League(140, "La Liga"),
            new League(135, "Serie A"),
            new League(78, "Bundesliga"),
            new League(61, "Ligue 1"));

    private Leagues() {}

    /**
     * Returns the display name of a league, or a readable fallback for an unknown identifier.
     *
     * @param id API-Football league identifier
     * @return display name
     */
    public static String nameOf(int id) {
        return find(id).map(League::name).orElse("ligue " + id);
    }

    /**
     * Finds a league in the fixed list.
     *
     * @param id API-Football league identifier
     * @return matching league when present
     */
    public static Optional<League> find(int id) {
        return ALL.stream().filter(league -> league.id() == id).findFirst();
    }
}
