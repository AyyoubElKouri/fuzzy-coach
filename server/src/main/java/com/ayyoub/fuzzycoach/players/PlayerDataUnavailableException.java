package com.ayyoub.fuzzycoach.players;

/**
 * Failure raised when neither the API, the cache nor the demo data can answer for a player.
 */
public class PlayerDataUnavailableException extends RuntimeException {

    /**
     * Creates a failure with a readable French message.
     *
     * @param message description shown to the client
     */
    public PlayerDataUnavailableException(String message) {
        super(message);
    }
}
