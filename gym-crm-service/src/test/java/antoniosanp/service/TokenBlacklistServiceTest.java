package antoniosanp.service;

import antoniosanp.domain.RevokedToken;
import antoniosanp.domain.TokenType;
import antoniosanp.exception.ValidationException;
import antoniosanp.repository.RevokedTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TokenBlacklistServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-19T18:00:00Z");

    @Mock
    private RevokedTokenRepository revokedTokenRepository;

    private TokenBlacklistService tokenBlacklistService;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        tokenBlacklistService = new TokenBlacklistService(revokedTokenRepository, fixedClock);
    }

    @Test
    void revokeToken_shouldPersistTrimmedTokenWithClockTimestampWhenNew() {
        Instant expiresAt = FIXED_NOW.plusSeconds(900);
        when(revokedTokenRepository.existsByJti("jti-access-1")).thenReturn(false);

        boolean revoked = tokenBlacklistService.revokeToken(
                "  jti-access-1  ",
                "  John.Smith  ",
                TokenType.ACCESS,
                expiresAt
        );

        assertTrue(revoked);
        ArgumentCaptor<RevokedToken> captor = ArgumentCaptor.forClass(RevokedToken.class);
        verify(revokedTokenRepository).save(captor.capture());

        RevokedToken saved = captor.getValue();
        assertNull(saved.getId());
        assertEquals("jti-access-1", saved.getJti());
        assertEquals("John.Smith", saved.getUsername());
        assertEquals(TokenType.ACCESS, saved.getTokenType());
        assertEquals(expiresAt, saved.getExpiresAt());
        assertEquals(FIXED_NOW, saved.getRevokedAt());
    }

    @Test
    void revokeToken_shouldReturnFalseAndNotSaveWhenAlreadyBlacklisted() {
        Instant expiresAt = FIXED_NOW.plusSeconds(3600);
        when(revokedTokenRepository.existsByJti("jti-refresh-1")).thenReturn(true);

        boolean revoked = tokenBlacklistService.revokeToken(
                "jti-refresh-1",
                "John.Smith",
                TokenType.REFRESH,
                expiresAt
        );

        assertFalse(revoked);
        verify(revokedTokenRepository, never()).save(any());
    }

    @Test
    void revokeToken_shouldValidateRequiredArguments() {
        Instant expiresAt = FIXED_NOW.plusSeconds(600);

        assertThrows(ValidationException.class, () ->
                tokenBlacklistService.revokeToken(null, "John.Smith", TokenType.ACCESS, expiresAt));
        assertThrows(ValidationException.class, () ->
                tokenBlacklistService.revokeToken("   ", "John.Smith", TokenType.ACCESS, expiresAt));
        assertThrows(ValidationException.class, () ->
                tokenBlacklistService.revokeToken("jti-1", null, TokenType.ACCESS, expiresAt));
        assertThrows(ValidationException.class, () ->
                tokenBlacklistService.revokeToken("jti-1", "  ", TokenType.ACCESS, expiresAt));
        assertThrows(ValidationException.class, () ->
                tokenBlacklistService.revokeToken("jti-1", "John.Smith", null, expiresAt));
        assertThrows(ValidationException.class, () ->
                tokenBlacklistService.revokeToken("jti-1", "John.Smith", TokenType.ACCESS, null));

        verifyNoInteractions(revokedTokenRepository);
    }

    @Test
    void isRevoked_shouldReturnFalseForNullOrBlankAndDelegateTrimmedJti() {
        assertFalse(tokenBlacklistService.isRevoked(null));
        assertFalse(tokenBlacklistService.isRevoked("   "));
        verifyNoInteractions(revokedTokenRepository);

        when(revokedTokenRepository.existsByJti("jti-123")).thenReturn(true);
        when(revokedTokenRepository.existsByJti("jti-456")).thenReturn(false);

        assertTrue(tokenBlacklistService.isRevoked("  jti-123 "));
        assertFalse(tokenBlacklistService.isRevoked("jti-456"));
    }

    @Test
    void purgeExpiredTokensAndScheduledCleanup_shouldDeleteExpiredRowsUsingClockCutoff() {
        when(revokedTokenRepository.deleteExpiredTokens(FIXED_NOW))
                .thenReturn(5)
                .thenReturn(0);

        int deleted = tokenBlacklistService.purgeExpiredTokens();
        assertEquals(5, deleted);

        tokenBlacklistService.scheduledCleanup();

        verify(revokedTokenRepository, times(2)).deleteExpiredTokens(FIXED_NOW);
    }
}
