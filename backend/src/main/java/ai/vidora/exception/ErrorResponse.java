package ai.vidora.exception;

import java.time.Instant;
import java.util.Map;

public record ErrorResponse(
        boolean success,
        String code,
        String message,
        Map<String, String> fieldErrors,
        String requestId,
        Instant timestamp
) {
    public static ErrorResponse of(String code, String message, String requestId) {
        return new ErrorResponse(false, code, message, null, requestId, Instant.now());
    }

    public static ErrorResponse validation(String message, Map<String, String> fieldErrors, String requestId) {
        return new ErrorResponse(false, "VALIDATION_ERROR", message, fieldErrors, requestId, Instant.now());
    }
}
