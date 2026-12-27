package antoniosanp.security;

import antoniosanp.domain.TokenType;
import antoniosanp.exception.AuthenticationException;
import antoniosanp.service.TokenBlacklistService;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.nimbusds.jose.proc.SecurityContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
public class JwtService {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);

    public static final String CLAIM_TOKEN_TYPE = "token_type";
    public static final String CLAIM_ROLE = "role";
    private static final String HMAC_SHA256 = "HmacSHA256";
    private static final int MIN_SECRET_BYTES = 32;

    private final JwtEncoder jwtEncoder;
    private final JwtDecoder jwtDecoder;
    private final Duration accessExpiration;
    private final Duration refreshExpiration;
    private final TokenBlacklistService tokenBlacklistService;
    private final UserDetailsService userDetailsService;
    private final Clock clock;

    public JwtService(
            @Value("${gym.security.jwt.secret}") String secret,
            @Value("${gym.security.jwt.access-expiration-ms:900000}") long accessExpirationMs,
            @Value("${gym.security.jwt.refresh-expiration-ms:604800000}") long refreshExpirationMs,
            TokenBlacklistService tokenBlacklistService,
            UserDetailsService userDetailsService,
            Clock clock
    ) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("JWT secret must not be null or blank");
        }
        byte[] secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalArgumentException("JWT secret must be at least 32 bytes (256 bits) for HS256");
        }
        if (accessExpirationMs <= 0) {
            throw new IllegalArgumentException("Access token expiration must be positive");
        }
        if (refreshExpirationMs <= accessExpirationMs) {
            throw new IllegalArgumentException("Refresh token expiration must be greater than access token expiration");
        }

        SecretKey secretKey = new SecretKeySpec(secretBytes, HMAC_SHA256);
        this.jwtEncoder = new NimbusJwtEncoder(new ImmutableSecret<SecurityContext>(secretKey));

        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(secretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        JwtTimestampValidator timestampValidator = new JwtTimestampValidator(Duration.ZERO);
        timestampValidator.setClock(clock);
        decoder.setJwtValidator(timestampValidator);
        this.jwtDecoder = decoder;

        this.accessExpiration = Duration.ofMillis(accessExpirationMs);
        this.refreshExpiration = Duration.ofMillis(refreshExpirationMs);
        this.tokenBlacklistService = tokenBlacklistService;
        this.userDetailsService = userDetailsService;
        this.clock = clock;
    }

    public TokenPair issueTokenPair(String username, GymRole role) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username is required to issue JWT token pair");
        }
        if (role == null) {
            throw new IllegalArgumentException("Role is required to issue JWT token pair");
        }

        String normalizedUsername = username.trim();
        Instant now = clock.instant();
        Instant accessExp = now.plus(accessExpiration);
        Instant refreshExp = now.plus(refreshExpiration);

        String accessToken = encodeToken(normalizedUsername, role, TokenType.ACCESS, now, accessExp);
        String refreshToken = encodeToken(normalizedUsername, role, TokenType.REFRESH, now, refreshExp);

        return new TokenPair(accessToken, refreshToken, accessExp, refreshExp);
    }

    public String issueServiceToken(String serviceName) {
        if (serviceName == null || serviceName.isBlank()) {
            throw new IllegalArgumentException("Service name is required to issue service JWT");
        }
        Instant now = clock.instant();
        Instant expiresAt = now.plus(accessExpiration);
        return encodeToken(serviceName.trim(), GymRole.SERVICE, TokenType.ACCESS, now, expiresAt);
    }

    @Transactional(readOnly = true)
    public DecodedToken validateAccessToken(String rawToken) {
        DecodedToken decoded = decodeAndVerifySignature(rawToken);
        if (decoded.tokenType() != TokenType.ACCESS) {
            throw new AuthenticationException("Invalid token type: expected ACCESS token");
        }
        if (tokenBlacklistService.isRevoked(decoded.jti())) {
            throw new AuthenticationException("Access token has been revoked");
        }
        return decoded;
    }

    @Transactional
    public TokenPair rotateRefreshToken(String rawRefreshToken) {
        DecodedToken decoded = decodeAndVerifySignature(rawRefreshToken);
        if (decoded.tokenType() != TokenType.REFRESH) {
            throw new AuthenticationException("Invalid token type: expected REFRESH token");
        }

        boolean newlyRevoked = tokenBlacklistService.revokeToken(
                decoded.jti(),
                decoded.username(),
                TokenType.REFRESH,
                decoded.expiresAt()
        );
        if (!newlyRevoked) {
            log.warn("Rejected replay of already-used refresh token: jti={}, username={}",
                    decoded.jti(), decoded.username());
            throw new AuthenticationException("Refresh token has already been used or revoked");
        }

        GymRole currentRole = resolveActiveAccountRole(decoded.username());
        log.info("Rotated single-use refresh token for username={}", decoded.username());
        return issueTokenPair(decoded.username(), currentRole);
    }

    public DecodedToken decodeAndVerifySignature(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new AuthenticationException("Bearer token is missing or blank");
        }
        try {
            Jwt jwt = jwtDecoder.decode(rawToken.trim());
            String jti = jwt.getId();
            String subject = jwt.getSubject();
            String typeClaim = jwt.getClaimAsString(CLAIM_TOKEN_TYPE);
            String roleClaim = jwt.getClaimAsString(CLAIM_ROLE);
            Instant issuedAt = jwt.getIssuedAt();
            Instant expiresAt = jwt.getExpiresAt();

            if (jti == null || jti.isBlank()
                    || subject == null || subject.isBlank()
                    || typeClaim == null || roleClaim == null
                    || expiresAt == null) {
                throw new AuthenticationException("Malformed JWT claims");
            }

            TokenType tokenType = TokenType.valueOf(typeClaim);
            GymRole role = GymRole.valueOf(roleClaim);
            return new DecodedToken(jti, subject, role, tokenType, issuedAt, expiresAt);
        } catch (JwtException | IllegalArgumentException ex) {
            throw new AuthenticationException("Invalid or expired JWT token");
        }
    }

    private String encodeToken(
            String username,
            GymRole role,
            TokenType tokenType,
            Instant issuedAt,
            Instant expiresAt
    ) {
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .id(UUID.randomUUID().toString())
                .subject(username)
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .claim(CLAIM_TOKEN_TYPE, tokenType.name())
                .claim(CLAIM_ROLE, role.name())
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private GymRole resolveActiveAccountRole(String username) {
        try {
            UserDetails details = userDetailsService.loadUserByUsername(username);
            if (details instanceof GymUserPrincipal gymPrincipal) {
                return gymPrincipal.getRole();
            }
            boolean isTrainer = details.getAuthorities().stream()
                    .anyMatch(a -> GymRole.TRAINER.authority().equals(a.getAuthority()));
            return isTrainer ? GymRole.TRAINER : GymRole.TRAINEE;
        } catch (UsernameNotFoundException ex) {
            throw new AuthenticationException("User account not found for refresh token: " + username);
        }
    }
}
