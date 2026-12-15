package com.ayyoub.fuzzycoach.web;

import com.ayyoub.fuzzycoach.fuzzylogic.exception.FuzzyException;
import com.ayyoub.fuzzycoach.players.PlayerDataUnavailableException;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Turns client mistakes into clear {@code 400 Bad Request} responses.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    /**
     * Handles invalid engine configurations, invalid rules, and invalid values.
     *
     * @param error failure raised while reading or running the engine
     * @return a {@code 400} response with a readable message
     */
    @ExceptionHandler({FuzzyException.class, IllegalArgumentException.class})
    public ResponseEntity<ApiError> handleInvalidRequest(RuntimeException error) {
        String message = error.getMessage() == null ? "Requête invalide" : error.getMessage();

        return ResponseEntity.badRequest().body(new ApiError(message));
    }

    /**
     * Handles a body that cannot be parsed as JSON.
     *
     * @param error parsing failure
     * @return a {@code 400} response with a readable message
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableBody(HttpMessageNotReadableException error) {
        return ResponseEntity.badRequest()
                .body(new ApiError("Corps de requête illisible ou mal formé"));
    }

    /**
     * Handles a player whose data is neither available from the API nor from the cache.
     *
     * @param error unavailable player data
     * @return a {@code 503} response with a readable message
     */
    @ExceptionHandler(PlayerDataUnavailableException.class)
    public ResponseEntity<ApiError> handleUnavailablePlayer(PlayerDataUnavailableException error) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new ApiError(error.getMessage()));
    }

    /**
     * Error body returned to the client.
     *
     * @param error human-readable failure description
     */
    public record ApiError(String error) {}
}
