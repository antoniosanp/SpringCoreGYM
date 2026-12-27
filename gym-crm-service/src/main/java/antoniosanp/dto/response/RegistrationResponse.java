package antoniosanp.dto.response;

import antoniosanp.security.TokenPair;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Generated credentials and initial JWT token pair returned after Trainee or Trainer registration")
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RegistrationResponse(
        @Schema(description = "Generated unique username", example = "John.Smith")
        String username,

        @Schema(description = "Generated 10-character alphanumeric password", example = "Ab12Cd34Ef")
        String password,

        @Schema(description = "Initial Bearer JWT access token")
        String accessToken,

        @Schema(description = "Initial single-use JWT refresh token")
        String refreshToken,

        @Schema(description = "Authorization scheme", example = "Bearer")
        String tokenType
) {
    public RegistrationResponse(String username, String password) {
        this(username, password, null, null, null);
    }

    public static RegistrationResponse withTokens(String username, String password, TokenPair pair) {
        return new RegistrationResponse(
                username,
                password,
                pair.accessToken(),
                pair.refreshToken(),
                AuthTokenResponse.BEARER_TYPE
        );
    }
}
