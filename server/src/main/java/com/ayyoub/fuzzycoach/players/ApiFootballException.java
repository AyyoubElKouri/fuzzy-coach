package com.ayyoub.fuzzycoach.players;

/**
 * Failure raised when API-Football cannot answer: missing key, quota, network or API error.
 */
public class ApiFootballException extends RuntimeException {

    /**
     * Creates a failure with a readable French message.
     *
     * @param message description shown to the client
     */
    public ApiFootballException(String message) {
        super(message);
    }
}
