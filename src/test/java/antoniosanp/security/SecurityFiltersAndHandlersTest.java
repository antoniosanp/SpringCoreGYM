package antoniosanp.security;

import antoniosanp.config.SecurityConfig;
import antoniosanp.domain.TokenType;
import antoniosanp.domain.User;
import antoniosanp.exception.AuthenticationException;
import antoniosanp.exception.GlobalExceptionHandler;
import antoniosanp.service.TokenBlacklistService;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SecurityFiltersAndHandlersTest {

    private static final Instant NOW = Instant.parse("2026-12-19T19:30:00Z");

    @Mock
    private JwtService jwtService;

    @Mock
    private UserDetailsService userDetailsService;

    @Mock
    private TokenBlacklistService tokenBlacklistService;

    private JsonMapper jsonMapper;
    private RestAuthenticationEntryPoint authenticationEntryPoint;
    private RestAccessDeniedHandler accessDeniedHandler;
    private JwtAuthenticationFilter jwtAuthenticationFilter;
    private JwtLogoutHandler jwtLogoutHandler;
    private RestLogoutSuccessHandler logoutSuccessHandler;

    @BeforeEach
    void setUp() {
        jsonMapper = JsonMapper.builder().build();
        authenticationEntryPoint = new RestAuthenticationEntryPoint(jsonMapper);
        accessDeniedHandler = new RestAccessDeniedHandler(jsonMapper);
        jwtAuthenticationFilter = new JwtAuthenticationFilter(jwtService, userDetailsService, authenticationEntryPoint);
        jwtLogoutHandler = new JwtLogoutHandler(jwtService, tokenBlacklistService);
        logoutSuccessHandler = new RestLogoutSuccessHandler(authenticationEntryPoint);
        SecurityContextHolder.clearContext();
        MDC.put(GlobalExceptionHandler.MDC_TRANSACTION_ID, "tx-sec-001");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        MDC.clear();
    }

    @Test
    void jwtFilter_shouldPassThroughWithoutBearerAndAuthenticateWithValidBearerToken() throws Exception {
        MockHttpServletRequest anonReq = new MockHttpServletRequest("GET", "/api/v1/trainees");
        MockHttpServletResponse anonRes = new MockHttpServletResponse();
        AtomicReference<Authentication> capturedAnonAuth = new AtomicReference<>();

        jwtAuthenticationFilter.doFilter(anonReq, anonRes, (req, res) ->
                capturedAnonAuth.set(SecurityContextHolder.getContext().getAuthentication()));

        assertNull(capturedAnonAuth.get());
        verifyNoInteractions(jwtService);

        DecodedToken decoded = new DecodedToken(
                "jti-100", "John.Smith", GymRole.TRAINEE, TokenType.ACCESS, NOW, NOW.plusSeconds(900)
        );
        User user = new User(1L, "John", "Smith", "John.Smith", "$2a$10$hash", true);
        when(jwtService.validateAccessToken("valid.jwt.token")).thenReturn(decoded);
        when(userDetailsService.loadUserByUsername("John.Smith"))
                .thenReturn(GymUserPrincipal.from(user, GymRole.TRAINEE));

        MockHttpServletRequest authReq = new MockHttpServletRequest("GET", "/api/v1/trainees/John.Smith");
        authReq.addHeader(HttpHeaders.AUTHORIZATION, "Bearer valid.jwt.token");
        MockHttpServletResponse authRes = new MockHttpServletResponse();
        AtomicReference<Authentication> capturedAuth = new AtomicReference<>();

        jwtAuthenticationFilter.doFilter(authReq, authRes, (req, res) ->
                capturedAuth.set(SecurityContextHolder.getContext().getAuthentication()));

        assertNotNull(capturedAuth.get());
        assertEquals("John.Smith", capturedAuth.get().getName());
        assertSame(decoded, authReq.getAttribute(JwtAuthenticationFilter.DECODED_TOKEN_ATTR));
    }

    @Test
    void jwtFilter_shouldRejectRevokedInvalidOrDeletedUserTokenWith401ErrorResponse() throws Exception {
        when(jwtService.validateAccessToken("revoked.jwt.token"))
                .thenThrow(new AuthenticationException("Access token has been revoked"));

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/training-types");
        req.addHeader(HttpHeaders.AUTHORIZATION, "Bearer revoked.jwt.token");
        MockHttpServletResponse res = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        jwtAuthenticationFilter.doFilter(req, res, chain);

        verifyNoInteractions(chain);
        assertEquals(401, res.getStatus());
        assertEquals("Bearer", res.getHeader(HttpHeaders.WWW_AUTHENTICATE));
        String body = res.getContentAsString();
        assertTrue(body.contains("\"status\":401"));
        assertTrue(body.contains("Access token has been revoked"));
        assertTrue(body.contains("tx-sec-001"));

        // Deleted user scenario
        DecodedToken orphanDecoded = new DecodedToken(
                "jti-200", "Deleted.User", GymRole.TRAINEE, TokenType.ACCESS, NOW, NOW.plusSeconds(900)
        );
        when(jwtService.validateAccessToken("orphan.jwt.token")).thenReturn(orphanDecoded);
        when(userDetailsService.loadUserByUsername("Deleted.User"))
                .thenThrow(new UsernameNotFoundException("User not found"));

        MockHttpServletRequest orphanReq = new MockHttpServletRequest("GET", "/api/v1/trainees/Deleted.User");
        orphanReq.addHeader(HttpHeaders.AUTHORIZATION, "Bearer orphan.jwt.token");
        MockHttpServletResponse orphanRes = new MockHttpServletResponse();

        jwtAuthenticationFilter.doFilter(orphanReq, orphanRes, chain);
        assertEquals(401, orphanRes.getStatus());
    }

    @Test
    void logoutHandlers_shouldRevokeAccessAndMatchingRefreshTokenAndReturn200Or401WhenUnauthenticated() throws Exception {
        Instant accessExp = NOW.plusSeconds(900);
        Instant refreshExp = NOW.plusSeconds(86_400);
        DecodedToken accessDecoded = new DecodedToken(
                "jti-acc-1", "John.Smith", GymRole.TRAINEE, TokenType.ACCESS, NOW, accessExp
        );
        DecodedToken refreshDecoded = new DecodedToken(
                "jti-ref-1", "John.Smith", GymRole.TRAINEE, TokenType.REFRESH, NOW, refreshExp
        );

        MockHttpServletRequest logoutReq = new MockHttpServletRequest("POST", "/api/v1/auth/logout");
        logoutReq.setAttribute(JwtAuthenticationFilter.DECODED_TOKEN_ATTR, accessDecoded);
        logoutReq.addHeader(JwtLogoutHandler.HEADER_REFRESH_TOKEN, "refresh.jwt.token");
        MockHttpServletResponse logoutRes = new MockHttpServletResponse();

        when(jwtService.decodeAndVerifySignature("refresh.jwt.token")).thenReturn(refreshDecoded);

        jwtLogoutHandler.logout(logoutReq, logoutRes, null);
        logoutSuccessHandler.onLogoutSuccess(logoutReq, logoutRes, null);

        verify(tokenBlacklistService).revokeToken("jti-acc-1", "John.Smith", TokenType.ACCESS, accessExp);
        verify(tokenBlacklistService).revokeToken("jti-ref-1", "John.Smith", TokenType.REFRESH, refreshExp);
        assertEquals(200, logoutRes.getStatus());

        // Mismatched refresh token user must not revoke another user's refresh token
        DecodedToken otherUserRefresh = new DecodedToken(
                "jti-ref-other", "Other.User", GymRole.TRAINER, TokenType.REFRESH, NOW, refreshExp
        );
        MockHttpServletRequest mismatchReq = new MockHttpServletRequest("POST", "/api/v1/auth/logout");
        mismatchReq.setAttribute(JwtAuthenticationFilter.DECODED_TOKEN_ATTR, accessDecoded);
        mismatchReq.addHeader(JwtLogoutHandler.HEADER_REFRESH_TOKEN, "other.refresh.jwt");
        MockHttpServletResponse mismatchRes = new MockHttpServletResponse();
        when(jwtService.decodeAndVerifySignature("other.refresh.jwt")).thenReturn(otherUserRefresh);

        jwtLogoutHandler.logout(mismatchReq, mismatchRes, null);
        verify(tokenBlacklistService, never()).revokeToken(eq("jti-ref-other"), anyString(), any(), any());

        // Unauthenticated logout without token must return 401
        MockHttpServletRequest unauthReq = new MockHttpServletRequest("POST", "/api/v1/auth/logout");
        MockHttpServletResponse unauthRes = new MockHttpServletResponse();

        jwtLogoutHandler.logout(unauthReq, unauthRes, null);
        logoutSuccessHandler.onLogoutSuccess(unauthReq, unauthRes, null);

        assertEquals(401, unauthRes.getStatus());
        assertTrue(unauthRes.getContentAsString().contains("\"status\":401"));
    }

    @Test
    void accessDeniedHandlerAndCorsConfiguration_shouldFormat403JsonAndParseAllowedOrigins() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/trainees/Other.User");
        MockHttpServletResponse res = new MockHttpServletResponse();

        accessDeniedHandler.handle(req, res, new AccessDeniedException("Forbidden resource"));

        assertEquals(403, res.getStatus());
        String body = res.getContentAsString();
        assertTrue(body.contains("\"status\":403"));
        assertTrue(body.contains("Forbidden resource"));
        assertTrue(body.contains("tx-sec-001"));

        SecurityConfig securityConfig = new SecurityConfig();
        CorsConfigurationSource corsSource = securityConfig.corsConfigurationSource(
                "http://localhost:3000, http://localhost:4200",
                "GET, POST, PUT, PATCH, DELETE, OPTIONS",
                "Authorization, Content-Type, X-Transaction-Id",
                "Authorization, Location, X-Transaction-Id",
                true,
                3600L
        );

        CorsConfiguration cors = corsSource.getCorsConfiguration(req);
        assertNotNull(cors);
        assertEquals(List.of("http://localhost:3000", "http://localhost:4200"), cors.getAllowedOrigins());
        assertTrue(cors.getAllowedMethods().containsAll(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")));
        assertTrue(cors.getAllowedHeaders().contains("Authorization"));
        assertTrue(cors.getExposedHeaders().contains("X-Transaction-Id"));
        assertEquals(Boolean.TRUE, cors.getAllowCredentials());
        assertEquals(3600L, cors.getMaxAge());
    }
}
