package antoniosanp.dto.response;

import antoniosanp.security.TokenPair;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "JWT access and single-use refresh token pair")
public record AuthTokenResponse(
        @Schema(description = "Short-lived Bearer JWT access token")
        String accessToken,

        @Schema(description = "Single-use JWT refresh token for rotation")
        String refreshToken,

        @Schema(description = "Authorization scheme", example = "Bearer")
        String tokenType,

        @Schema(description = "UTC expiration timestamp of the access token")
        Instant accessExpiresAt,

        @Schema(description = "UTC expiration timestamp of the refresh token")
        Instant refreshExpiresAt
) {
    public static final String BEARER_TYPE = "Bearer";

    public static AuthTokenResponse from(TokenPair pair) {
        return new AuthTokenResponse(
                pair.accessToken(),
                pair.refreshToken(),
                BEARER_TYPE,
                pair.accessExpiresAt(),
                pair.refreshExpiresAt()
        );
    }
}
