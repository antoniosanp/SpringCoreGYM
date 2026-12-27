package antoniosanp.workload.security;

import com.nimbusds.jose.util.StandardCharset;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.time.Duration;
import java.util.Set;

@Component
public class JwtTokenValidator {

    private static final String HMAC_SHA256 = "HmacSHA256";
    private static final int MIN_SECRET_BYTES = 32;
    private static final String CLAIM_TOKEN_TYPE = "token_type";
    private static final String CLAIM_ROLE = "role";
    private static final String EXPECTED_TOKEN_TYPE = "ACCESS";
    private static final Set<String> ALLOWED_ROLES = Set.of("SERVICE", "TRAINER", "TRAINEE");

    private final JwtDecoder jwtDecoder;

    public JwtTokenValidator(@Value("${gym.security.jwt.secret}") String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("JWT secret must not be null or blank");
        }
        byte[] secretBytes = secret.getBytes(StandardCharset.UTF_8);
        if (secretBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalArgumentException("JWT secret must be at least 32 bytes for HS256");
        }
        SecretKey secretKey = new SecretKeySpec(secretBytes, HMAC_SHA256);
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(secretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(new JwtTimestampValidator(Duration.ZERO));
        this.jwtDecoder = decoder;
    }

    public DecodedPrincipal validate(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("Bearer token is missing or blank");
        }
        try {
            Jwt jwt = jwtDecoder.decode(rawToken.trim());
            String subject = jwt.getSubject();
            String tokenType = jwt.getClaimAsString(CLAIM_TOKEN_TYPE);
            String role = jwt.getClaimAsString(CLAIM_ROLE);

            if (subject == null || subject.isBlank() || tokenType == null || role == null) {
                throw new IllegalArgumentException("Malformed JWT claims");
            }
            if (!EXPECTED_TOKEN_TYPE.equals(tokenType)) {
                throw new IllegalArgumentException("Invalid token type: expected ACCESS");
            }
            if (!ALLOWED_ROLES.contains(role)) {
                throw new IllegalArgumentException("Unsupported role claim: " + role);
            }
            return new DecodedPrincipal(subject, role);
        } catch (JwtException ex) {
            throw new IllegalArgumentException("Invalid or expired JWT token", ex);
        }
    }

    public record DecodedPrincipal(String username, String role) {
        public String authority() {
            return "ROLE_" + role;
        }
    }
}
