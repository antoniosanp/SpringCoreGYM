package antoniosanp.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Credentials payload for username/password authentication")
public record LoginRequest(
        @Schema(description = "Registered Trainee or Trainer username", example = "John.Smith")
        @NotBlank(message = "Username is required")
        String username,

        @Schema(description = "Account password", example = "Ab12Cd34Ef")
        @NotBlank(message = "Password is required")
        String password
) {
}
