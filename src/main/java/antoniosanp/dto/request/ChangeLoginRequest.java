package antoniosanp.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Request payload to change a user's password")
public record ChangeLoginRequest(
        @Schema(description = "Account username", example = "John.Smith")
        @NotBlank(message = "Username is required")
        String username,

        @Schema(description = "Current password", example = "Ab12Cd34Ef")
        @NotBlank(message = "Old password is required")
        String oldPassword,

        @Schema(description = "New password (6 to 100 characters)", example = "NewPass123")
        @NotBlank(message = "New password is required")
        @Size(min = 6, max = 100, message = "New password must be between 6 and 100 characters")
        String newPassword
) {
}
