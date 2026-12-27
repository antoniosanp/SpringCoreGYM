package antoniosanp.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Request payload to rotate a single-use Refresh Token into a new JWT pair")
public record RefreshTokenRequest(
        @Schema(description = "Valid unused JWT refresh token")
        @NotBlank(message = "Refresh token is required")
        String refreshToken
) {
}
