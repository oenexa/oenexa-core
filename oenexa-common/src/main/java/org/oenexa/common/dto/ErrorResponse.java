package org.oenexa.common.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Standard enterprise error response complying with OENEXA Unified API Format:
 * {
 *   "success": false,
 *   "message": "...",
 *   "errors": [...]
 * }
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErrorResponse {

    @Builder.Default
    private boolean success = false;

    private int status;
    private String error;
    private String message;
    private String path;

    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();

    private List<ValidationError> errors;

    public static ErrorResponse of(int status, String error, String message, String path) {
        return ErrorResponse.builder()
                .success(false)
                .status(status)
                .error(error)
                .message(message)
                .path(path)
                .build();
    }

    public static ErrorResponse validation(String message, String path, List<ValidationError> errors) {
        return ErrorResponse.builder()
                .success(false)
                .status(400)
                .error("Bad Request")
                .message(message)
                .path(path)
                .errors(errors)
                .build();
    }
}
