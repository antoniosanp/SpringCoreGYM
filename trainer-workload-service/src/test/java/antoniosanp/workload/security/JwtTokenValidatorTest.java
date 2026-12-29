package antoniosanp.workload.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.nimbusds.jose.proc.SecurityContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtTokenValidatorTest {

    private static final String SECRET = "test-jwt-secret-key-must-be-at-least-32-bytes-long";
    private JwtEncoder encoder;
    private JwtTokenValidator validator;

    @BeforeEach
    void setUp() {
        SecretKeySpec key = new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        encoder = new NimbusJwtEncoder(new ImmutableSecret<SecurityContext>(key));
        validator = new JwtTokenValidator(SECRET);
    }

    @Test
    void validate_validServiceAccessToken_returnsPrincipal() {
        String token = sign("gym-crm-service", "ACCESS", "SERVICE", Instant.now().plusSeconds(300));

        JwtTokenValidator.DecodedPrincipal principal = validator.validate(token);

        assertEquals("gym-crm-service", principal.username());
        assertEquals("SERVICE", principal.role());
        assertEquals("ROLE_SERVICE", principal.authority());
    }

    @Test
    void validate_refreshToken_throwsException() {
        String token = sign("John.Doe", "REFRESH", "TRAINER", Instant.now().plusSeconds(300));

        assertThrows(IllegalArgumentException.class, () -> validator.validate(token));
    }

    @Test
    void validate_expiredToken_throwsException() {
        String token = sign("gym-crm-service", "ACCESS", "SERVICE", Instant.now().minusSeconds(60));

        assertThrows(IllegalArgumentException.class, () -> validator.validate(token));
    }

    @Test
    void validate_unsupportedRole_throwsException() {
        String token = sign("user", "ACCESS", "ADMIN", Instant.now().plusSeconds(300));

        assertThrows(IllegalArgumentException.class, () -> validator.validate(token));
    }

    @Test
    void constructor_shortOrBlankSecret_throwsException() {
        assertThrows(IllegalArgumentException.class, () -> new JwtTokenValidator("too-short"));
        assertThrows(IllegalArgumentException.class, () -> new JwtTokenValidator("   "));
        assertThrows(IllegalArgumentException.class, () -> new JwtTokenValidator(null));
    }

    @Test
    void validate_blankOrMalformedToken_throwsException() {
        assertThrows(IllegalArgumentException.class, () -> validator.validate(null));
        assertThrows(IllegalArgumentException.class, () -> validator.validate("  "));
        assertThrows(IllegalArgumentException.class, () -> validator.validate("not-a-jwt"));
    }

    @Test
    void validate_missingClaims_throwsException() {
        Instant expiresAt = Instant.now().plusSeconds(300);
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject("gym-crm-service")
                .issuedAt(expiresAt.minusSeconds(60))
                .expiresAt(expiresAt)
                .claim("token_type", "ACCESS")
                .build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();

        assertThrows(IllegalArgumentException.class, () -> validator.validate(token));
    }

    private String sign(String subject, String tokenType, String role, Instant expiresAt) {
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(subject)
                .issuedAt(expiresAt.minusSeconds(600))
                .expiresAt(expiresAt)
                .claim("token_type", tokenType)
                .claim("role", role)
                .build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
