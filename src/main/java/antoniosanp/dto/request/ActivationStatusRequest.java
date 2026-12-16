package antoniosanp.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Request payload to activate or deactivate a user profile (non-idempotent)")
public record ActivationStatusRequest(
        @Schema(description = "Target active state", example = "false")
        @NotNull(message = "Active status is required")
        Boolean isActive
) {
}
