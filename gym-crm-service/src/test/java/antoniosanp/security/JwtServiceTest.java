package antoniosanp.security;

import antoniosanp.domain.TokenType;
import antoniosanp.domain.User;
import antoniosanp.exception.AuthenticationException;
import antoniosanp.service.TokenBlacklistService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JwtServiceTest {

    private static final String TEST_SECRET = "0123456789abcdef0123456789abcdef-hs256-test-key";
    private static final String OTHER_SECRET = "fedcba9876543210fedcba9876543210-other-test-key";
    private static final long ACCESS_TTL_MS = 900_000L;
    private static final long REFRESH_TTL_MS = 604_800_000L;
    private static final Instant START_INSTANT = Instant.parse("2026-12-19T18:00:00Z");

    @Mock
    private TokenBlacklistService tokenBlacklistService;

    @Mock
    private UserDetailsService userDetailsService;

    private MutableClock clock;
    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(START_INSTANT);
        jwtService = new JwtService(
                TEST_SECRET,
                ACCESS_TTL_MS,
                REFRESH_TTL_MS,
                tokenBlacklistService,
                userDetailsService,
                clock
        );
    }

    @Test
    void constructorAndIssueTokenPair_shouldEnforceConfigurationAndArgumentGuardrails() {
        assertThrows(IllegalArgumentException.class, () ->
                new JwtService(" ", ACCESS_TTL_MS, REFRESH_TTL_MS, tokenBlacklistService, userDetailsService, clock));
        assertThrows(IllegalArgumentException.class, () ->
                new JwtService("too-short-secret", ACCESS_TTL_MS, REFRESH_TTL_MS, tokenBlacklistService, userDetailsService, clock));
        assertThrows(IllegalArgumentException.class, () ->
                new JwtService(TEST_SECRET, 0, REFRESH_TTL_MS, tokenBlacklistService, userDetailsService, clock));
        assertThrows(IllegalArgumentException.class, () ->
                new JwtService(TEST_SECRET, ACCESS_TTL_MS, ACCESS_TTL_MS, tokenBlacklistService, userDetailsService, clock));

        assertThrows(IllegalArgumentException.class, () -> jwtService.issueTokenPair(" ", GymRole.TRAINEE));
        assertThrows(IllegalArgumentException.class, () -> jwtService.issueTokenPair("John.Smith", null));
    }

    @Test
    void issueAndValidateAccessToken_shouldVerifyClaimsRejectRefreshTypeAndRejectBlacklistedTokens() {
        TokenPair pair = jwtService.issueTokenPair("  John.Smith  ", GymRole.TRAINEE);

        assertNotNull(pair.accessToken());
        assertNotNull(pair.refreshToken());
        assertNotEquals(pair.accessToken(), pair.refreshToken());
        assertEquals(START_INSTANT.plusMillis(ACCESS_TTL_MS), pair.accessExpiresAt());
        assertEquals(START_INSTANT.plusMillis(REFRESH_TTL_MS), pair.refreshExpiresAt());

        DecodedToken accessDecoded = jwtService.decodeAndVerifySignature(pair.accessToken());
        DecodedToken refreshDecoded = jwtService.decodeAndVerifySignature(pair.refreshToken());
        assertNotEquals(accessDecoded.jti(), refreshDecoded.jti());
        assertEquals(TokenType.ACCESS, accessDecoded.tokenType());
        assertEquals(TokenType.REFRESH, refreshDecoded.tokenType());

        when(tokenBlacklistService.isRevoked(accessDecoded.jti())).thenReturn(false);
        DecodedToken validated = jwtService.validateAccessToken(pair.accessToken());
        assertEquals("John.Smith", validated.username());
        assertEquals(GymRole.TRAINEE, validated.role());

        assertThrows(AuthenticationException.class, () -> jwtService.validateAccessToken(pair.refreshToken()));

        when(tokenBlacklistService.isRevoked(accessDecoded.jti())).thenReturn(true);
        assertThrows(AuthenticationException.class, () -> jwtService.validateAccessToken(pair.accessToken()));
    }

    @Test
    void validateAndDecode_shouldRejectExpiredTamperedMalformedOrBlankTokens() {
        TokenPair pair = jwtService.issueTokenPair("John.Smith", GymRole.TRAINER);

        assertThrows(AuthenticationException.class, () -> jwtService.decodeAndVerifySignature(null));
        assertThrows(AuthenticationException.class, () -> jwtService.decodeAndVerifySignature("   "));
        assertThrows(AuthenticationException.class, () -> jwtService.decodeAndVerifySignature("not.a.jwt"));

        JwtService otherKeyJwtService = new JwtService(
                OTHER_SECRET,
                ACCESS_TTL_MS,
                REFRESH_TTL_MS,
                tokenBlacklistService,
                userDetailsService,
                clock
        );
        assertThrows(AuthenticationException.class, () ->
                otherKeyJwtService.validateAccessToken(pair.accessToken()));

        clock.advance(Duration.ofMinutes(16));
        assertThrows(AuthenticationException.class, () -> jwtService.validateAccessToken(pair.accessToken()));

        clock.advance(Duration.ofDays(8));
        assertThrows(AuthenticationException.class, () -> jwtService.rotateRefreshToken(pair.refreshToken()));
    }

    @Test
    void rotateRefreshToken_shouldEnforceSingleUseRotationAndRejectReplayOrDeletedUser() {
        TokenPair initialPair = jwtService.issueTokenPair("John.Smith", GymRole.TRAINEE);
        DecodedToken initialRefresh = jwtService.decodeAndVerifySignature(initialPair.refreshToken());

        assertThrows(AuthenticationException.class, () -> jwtService.rotateRefreshToken(initialPair.accessToken()));

        clock.advance(Duration.ofMinutes(20));

        User user = new User(1L, "John", "Smith", "John.Smith", "$2a$10$hash", true);
        when(tokenBlacklistService.revokeToken(
                eq(initialRefresh.jti()),
                eq("John.Smith"),
                eq(TokenType.REFRESH),
                eq(initialRefresh.expiresAt())
        )).thenReturn(true).thenReturn(false);
        when(userDetailsService.loadUserByUsername("John.Smith"))
                .thenReturn(GymUserPrincipal.from(user, GymRole.TRAINEE));

        TokenPair rotatedPair = jwtService.rotateRefreshToken(initialPair.refreshToken());

        assertNotNull(rotatedPair);
        assertNotEquals(initialPair.accessToken(), rotatedPair.accessToken());
        assertNotEquals(initialPair.refreshToken(), rotatedPair.refreshToken());

        assertThrows(AuthenticationException.class, () -> jwtService.rotateRefreshToken(initialPair.refreshToken()));

        DecodedToken secondRefresh = jwtService.decodeAndVerifySignature(rotatedPair.refreshToken());
        when(tokenBlacklistService.revokeToken(
                eq(secondRefresh.jti()),
                eq("John.Smith"),
                eq(TokenType.REFRESH),
                eq(secondRefresh.expiresAt())
        )).thenReturn(true);
        when(userDetailsService.loadUserByUsername("John.Smith"))
                .thenThrow(new UsernameNotFoundException("Deleted"));

        assertThrows(AuthenticationException.class, () -> jwtService.rotateRefreshToken(rotatedPair.refreshToken()));
    }

    @Test
    void issueServiceToken_shouldCreateValidAccessTokenWithServiceRole() {
        assertThrows(IllegalArgumentException.class, () -> jwtService.issueServiceToken(" "));
        assertThrows(IllegalArgumentException.class, () -> jwtService.issueServiceToken(null));

        String token = jwtService.issueServiceToken("  gym-crm-service  ");
        DecodedToken decoded = jwtService.decodeAndVerifySignature(token);

        assertEquals("gym-crm-service", decoded.username());
        assertEquals(GymRole.SERVICE, decoded.role());
        assertEquals(TokenType.ACCESS, decoded.tokenType());
        assertEquals(START_INSTANT.plusMillis(ACCESS_TTL_MS), decoded.expiresAt());
    }

    private static final class MutableClock extends Clock {
        private Instant current;

        private MutableClock(Instant initial) {
            this.current = initial;
        }

        void advance(Duration duration) {
            this.current = this.current.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}
