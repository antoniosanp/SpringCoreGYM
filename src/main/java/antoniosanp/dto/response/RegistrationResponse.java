package antoniosanp.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Generated credentials returned after Trainee or Trainer registration")
public record RegistrationResponse(
        @Schema(description = "Generated unique username", example = "John.Smith")
        String username,

        @Schema(description = "Generated 10-character alphanumeric password", example = "Ab12Cd34Ef")
        String password
) {
}
