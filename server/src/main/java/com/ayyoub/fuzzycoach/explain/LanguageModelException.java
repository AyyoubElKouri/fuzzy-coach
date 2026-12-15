package com.ayyoub.fuzzycoach.explain;

/**
 * Failure raised when the local language model cannot answer.
 */
public class LanguageModelException extends RuntimeException {

    /**
     * Creates the exception.
     *
     * @param message readable reason
     */
    public LanguageModelException(String message) {
        super(message);
    }

    /**
     * Creates the exception with its cause.
     *
     * @param message readable reason
     * @param cause original failure
     */
    public LanguageModelException(String message, Throwable cause) {
        super(message, cause);
    }
}
