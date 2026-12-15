package com.ayyoub.fuzzycoach.web;

import com.ayyoub.fuzzycoach.players.League;
import com.ayyoub.fuzzycoach.players.Leagues;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Exposes the fixed list of selectable leagues.
 *
 * <p>No API-Football request is made: this list is static and saves the free quota.
 */
@RestController
@RequestMapping("/api/leagues")
public class LeagueController {

    /**
     * Returns the supported leagues.
     *
     * @return fixed leagues in display order
     */
    @GetMapping
    public List<League> leagues() {
        return Leagues.ALL;
    }
}
