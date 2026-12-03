package be.dries.festivalservice.dto;

import java.time.Instant;
import java.util.Map;

/**
 * Uniform error body for every error response, so clients always get the same JSON shape.
 * fieldErrors is empty for non-validation errors and holds "field -> message" for a 400.
 */
public record ErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> fieldErrors
) {
}
