package com.ayyoub.fuzzycoach.web;

import com.ayyoub.fuzzycoach.players.PlayerCharacteristicsResult;
import com.ayyoub.fuzzycoach.players.PlayerSearchResult;
import com.ayyoub.fuzzycoach.players.PlayerService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes real player data and normalized characteristics.
 */
@RestController
@RequestMapping("/api/players")
public class PlayerController {

    private final PlayerService playerService;

    /**
     * Creates the controller.
     *
     * @param playerService player orchestration service
     */
    public PlayerController(PlayerService playerService) {
        this.playerService = playerService;
    }

    /**
     * Searches players by name inside a league.
     *
     * @param name full or partial name, at least three characters
     * @param league API-Football league identifier; La Liga ({@code 140}) when omitted
     * @return matching players and the data source
     */
    @GetMapping("/search")
    public PlayerSearchResult search(
            @RequestParam(name = "name", required = false) String name,
            @RequestParam(name = "league", required = false) Integer league) {
        return playerService.search(name, league);
    }

    /**
     * Returns a player's normalized characteristics.
     *
     * @param id API-Football identifier or demo slug
     * @return computed characteristics and the data source
     */
    @GetMapping("/{id}/characteristics")
    public PlayerCharacteristicsResult characteristics(@PathVariable("id") String id) {
        return playerService.characteristics(id);
    }
}
