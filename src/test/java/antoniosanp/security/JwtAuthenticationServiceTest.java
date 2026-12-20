package antoniosanp.security;

import antoniosanp.domain.User;
import antoniosanp.dto.request.LoginRequest;
import antoniosanp.dto.request.RefreshTokenRequest;
import antoniosanp.dto.response.AuthTokenResponse;
import antoniosanp.exception.AccountLockedException;
import antoniosanp.exception.AuthenticationException;
import antoniosanp.exception.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-19T19:35:00Z");

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private BruteForceProtectionService bruteForceProtectionService;

    @Mock
    private JwtService jwtService;

    private JwtAuthenticationService jwtAuthenticationService;

    @BeforeEach
    void setUp() {
        jwtAuthenticationService = new JwtAuthenticationService(
                authenticationManager,
                bruteForceProtectionService,
                jwtService
        );
    }

    @Test
    void login_shouldVerifyLockAuthenticateViaSpringSecurityAndIssueTokenPair() {
        assertThrows(ValidationException.class, () -> jwtAuthenticationService.login(null));

        User user = new User(1L, "John", "Smith", "John.Smith", "$2a$10$hash", true);
        GymUserPrincipal principal = GymUserPrincipal.from(user, GymRole.TRAINEE);
        UsernamePasswordAuthenticationToken authenticated = new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities()
        );
        TokenPair expectedPair = new TokenPair("acc.jwt", "ref.jwt", NOW.plusSeconds(900), NOW.plusSeconds(86_400));

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(authenticated);
        when(jwtService.issueTokenPair("John.Smith", GymRole.TRAINEE)).thenReturn(expectedPair);

        AuthTokenResponse res = jwtAuthenticationService.login(new LoginRequest("  John.Smith  ", "Secret1234"));

        verify(bruteForceProtectionService).verifyNotLocked("John.Smith");
        assertEquals("acc.jwt", res.accessToken());
        assertEquals("ref.jwt", res.refreshToken());
        assertEquals("Bearer", res.tokenType());
    }

    @Test
    void login_shouldPropagateLockoutBeforeAuthManagerAndMapBadCredentialsToAuthenticationException() {
        doThrow(new AccountLockedException("Locked", NOW.plusSeconds(300), 300L))
                .when(bruteForceProtectionService).verifyNotLocked("Locked.User");

        assertThrows(AccountLockedException.class, () ->
                jwtAuthenticationService.login(new LoginRequest("Locked.User", "AnyPass")));
        verifyNoInteractions(authenticationManager);

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThrows(AuthenticationException.class, () ->
                jwtAuthenticationService.login(new LoginRequest("John.Smith", "WrongPass")));
    }

    @Test
    void refresh_shouldDelegateSingleUseRotationAndValidateNull() {
        assertThrows(ValidationException.class, () -> jwtAuthenticationService.refresh(null));

        TokenPair rotated = new TokenPair("new.acc", "new.ref", NOW.plusSeconds(900), NOW.plusSeconds(86_400));
        when(jwtService.rotateRefreshToken("old.ref")).thenReturn(rotated);

        AuthTokenResponse response = jwtAuthenticationService.refresh(new RefreshTokenRequest("old.ref"));

        assertEquals("new.acc", response.accessToken());
        assertEquals("new.ref", response.refreshToken());
        assertEquals("Bearer", response.tokenType());
    }
}
