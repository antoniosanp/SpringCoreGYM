package antoniosanp.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.Map;

@Schema(description = "Standardized API error response")
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(
        @Schema(description = "UTC timestamp of the error")
        Instant timestamp,

        @Schema(description = "HTTP status code", example = "400")
        int status,

        @Schema(description = "HTTP status reason", example = "Bad Request")
        String error,

        @Schema(description = "Human-readable error summary", example = "Validation failed")
        String message,

        @Schema(description = "Request path", example = "/api/v1/trainees")
        String path,

        @Schema(description = "Transaction correlation ID", example = "a3f1c2d4-...")
        String transactionId,

        @Schema(description = "Field-level validation errors (when applicable)")
        Map<String, String> fieldErrors
) {
}
