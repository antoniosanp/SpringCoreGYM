package antoniosanp.security;

import antoniosanp.domain.TokenType;
import antoniosanp.exception.AuthenticationException;
import antoniosanp.service.TokenBlacklistService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.LogoutHandler;
import org.springframework.stereotype.Component;

@Component
public class JwtLogoutHandler implements LogoutHandler {

    private static final Logger log = LoggerFactory.getLogger(JwtLogoutHandler.class);

    public static final String HEADER_REFRESH_TOKEN = "X-Refresh-Token";
    public static final String LOGOUT_AUTHENTICATED_ATTR = "logoutAuthenticated";

    private final JwtService jwtService;
    private final TokenBlacklistService tokenBlacklistService;

    public JwtLogoutHandler(JwtService jwtService, TokenBlacklistService tokenBlacklistService) {
        this.jwtService = jwtService;
        this.tokenBlacklistService = tokenBlacklistService;
    }

    @Override
    public void logout(HttpServletRequest request, HttpServletResponse response, Authentication authentication) {
        DecodedToken accessToken = resolveValidatedAccessToken(request);
        if (accessToken == null) {
            request.setAttribute(LOGOUT_AUTHENTICATED_ATTR, Boolean.FALSE);
            SecurityContextHolder.clearContext();
            return;
        }

        tokenBlacklistService.revokeToken(
                accessToken.jti(),
                accessToken.username(),
                TokenType.ACCESS,
                accessToken.expiresAt()
        );
        revokeOptionalRefreshToken(request, accessToken.username());

        request.setAttribute(LOGOUT_AUTHENTICATED_ATTR, Boolean.TRUE);
        SecurityContextHolder.clearContext();
        log.info("User logged out and access token revoked: username={}, jti={}",
                accessToken.username(), accessToken.jti());
    }

    private DecodedToken resolveValidatedAccessToken(HttpServletRequest request) {
        Object attr = request.getAttribute(JwtAuthenticationFilter.DECODED_TOKEN_ATTR);
        if (attr instanceof DecodedToken decoded) {
            return decoded;
        }

        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.regionMatches(
                true, 0, JwtAuthenticationFilter.BEARER_PREFIX, 0, JwtAuthenticationFilter.BEARER_PREFIX.length())) {
            return null;
        }

        String rawToken = authHeader.substring(JwtAuthenticationFilter.BEARER_PREFIX.length()).trim();
        try {
            return jwtService.validateAccessToken(rawToken);
        } catch (AuthenticationException ex) {
            return null;
        }
    }

    private void revokeOptionalRefreshToken(HttpServletRequest request, String expectedUsername) {
        String rawRefreshToken = request.getHeader(HEADER_REFRESH_TOKEN);
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        try {
            DecodedToken refreshDecoded = jwtService.decodeAndVerifySignature(rawRefreshToken);
            if (refreshDecoded.tokenType() == TokenType.REFRESH
                    && expectedUsername.equals(refreshDecoded.username())) {
                tokenBlacklistService.revokeToken(
                        refreshDecoded.jti(),
                        refreshDecoded.username(),
                        TokenType.REFRESH,
                        refreshDecoded.expiresAt()
                );
            }
        } catch (AuthenticationException ex) {
            log.debug("Ignored invalid optional refresh token during logout for username={}", expectedUsername);
        }
    }
}
