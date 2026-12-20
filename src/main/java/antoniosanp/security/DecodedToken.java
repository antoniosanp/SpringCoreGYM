package antoniosanp.security;

import antoniosanp.domain.TokenType;

import java.time.Instant;

public record DecodedToken(
        String jti,
        String username,
        GymRole role,
        TokenType tokenType,
        Instant issuedAt,
        Instant expiresAt
) {
}
