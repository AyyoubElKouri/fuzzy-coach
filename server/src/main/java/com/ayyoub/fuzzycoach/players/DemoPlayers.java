package com.ayyoub.fuzzycoach.players;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Loads the illustrative demo players shipped with the backend.
 *
 * <p>They are the fallback when API-Football is not configured, unreachable, out of quota, or when
 * a search has no cached answer. Their notes are fictitious and never presented as real data.
 */
@Component
public class DemoPlayers {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private static final String RESOURCE = "demo/players.json";

    private final List<DemoPlayer> players;

    private final String disclaimer;

    /**
     * Reads the demo data from the classpath.
     */
    public DemoPlayers() {
        try (InputStream input = new ClassPathResource(RESOURCE).getInputStream()) {
            DemoData data = MAPPER.readValue(input, DemoData.class);

            this.players = List.copyOf(data.players());
            this.disclaimer = data.disclaimer();
        } catch (IOException | RuntimeException error) {
            throw new IllegalStateException(
                    "Impossible de charger les joueurs de démonstration", error);
        }
    }

    /**
     * Returns the illustrative disclaimer.
     *
     * @return disclaimer shown to the user
     */
    public String disclaimer() {
        return disclaimer;
    }

    /**
     * Searches demo players by name or club.
     *
     * @param name searched text
     * @return matching demo players, in file order
     */
    public List<PlayerSummary> search(String name) {
        String needle = name.toLowerCase(Locale.ROOT);

        return players.stream()
                .filter(player -> player.name().toLowerCase(Locale.ROOT).contains(needle)
                        || player.club().toLowerCase(Locale.ROOT).contains(needle))
                .map(this::summary)
                .toList();
    }

    /**
     * Finds a demo player by identifier.
     *
     * @param id readable identifier
     * @return matching player when present
     */
    public Optional<DemoPlayer> find(String id) {
        return players.stream().filter(player -> player.id().equals(id)).findFirst();
    }

    /**
     * Converts a demo player into a summary.
     *
     * @param player demo player
     * @return player summary without nationality or photo
     */
    public PlayerSummary summary(DemoPlayer player) {
        return new PlayerSummary(
                player.id(),
                player.name(),
                player.club(),
                player.position(),
                player.age(),
                null,
                null);
    }

    /**
     * Shape of the demo JSON resource.
     *
     * @param disclaimer illustrative disclaimer
     * @param players demo players
     */
    record DemoData(String disclaimer, List<DemoPlayer> players) {}
}
