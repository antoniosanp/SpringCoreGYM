package antoniosanp.security;

import antoniosanp.dto.request.LoginRequest;
import antoniosanp.dto.request.RefreshTokenRequest;
import antoniosanp.dto.response.AuthTokenResponse;
import antoniosanp.exception.AuthenticationException;
import antoniosanp.exception.ValidationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
public class JwtAuthenticationService {

    private final AuthenticationManager authenticationManager;
    private final BruteForceProtectionService bruteForceProtectionService;
    private final JwtService jwtService;

    public JwtAuthenticationService(
            AuthenticationManager authenticationManager,
            BruteForceProtectionService bruteForceProtectionService,
            JwtService jwtService
    ) {
        this.authenticationManager = authenticationManager;
        this.bruteForceProtectionService = bruteForceProtectionService;
        this.jwtService = jwtService;
    }

    public AuthTokenResponse login(LoginRequest request) {
        if (request == null) {
            throw new ValidationException("Login request cannot be null");
        }
        String username = request.username().trim();
        bruteForceProtectionService.verifyNotLocked(username);

        try {
            Authentication authenticated = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username, request.password())
            );
            GymRole role = extractRole(authenticated);
            TokenPair tokenPair = jwtService.issueTokenPair(authenticated.getName(), role);
            return AuthTokenResponse.from(tokenPair);
        } catch (org.springframework.security.core.AuthenticationException ex) {
            throw new AuthenticationException("Invalid credentials for username: " + username);
        }
    }

    public AuthTokenResponse refresh(RefreshTokenRequest request) {
        if (request == null) {
            throw new ValidationException("Refresh token request cannot be null");
        }
        TokenPair rotatedPair = jwtService.rotateRefreshToken(request.refreshToken());
        return AuthTokenResponse.from(rotatedPair);
    }

    private GymRole extractRole(Authentication authentication) {
        if (authentication.getPrincipal() instanceof GymUserPrincipal principal) {
            return principal.getRole();
        }
        boolean isTrainer = authentication.getAuthorities().stream()
                .anyMatch(a -> GymRole.TRAINER.authority().equals(a.getAuthority()));
        return isTrainer ? GymRole.TRAINER : GymRole.TRAINEE;
    }
}
