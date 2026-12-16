package antoniosanp.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Request payload to update a Trainer profile (specialization is read-only)")
public record UpdateTrainerRequest(
        @Schema(description = "Trainer username (immutable, must match path)", example = "Michael.Brown")
        @NotBlank(message = "Username is required")
        String username,

        @Schema(description = "Updated first name", example = "Mike")
        @NotBlank(message = "First name is required")
        @Size(max = 100, message = "First name must not exceed 100 characters")
        String firstName,

        @Schema(description = "Updated last name", example = "Brown")
        @NotBlank(message = "Last name is required")
        @Size(max = 100, message = "Last name must not exceed 100 characters")
        String lastName,

        @Schema(description = "Specialization (read-only; if supplied, must match current specialization)", example = "FITNESS")
        String specialization,

        @Schema(description = "Active flag", example = "true")
        @NotNull(message = "Active status is required")
        Boolean isActive
) {
}
