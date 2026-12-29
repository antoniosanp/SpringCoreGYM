package antoniosanp.workload.security;

import antoniosanp.workload.exception.GlobalExceptionHandler;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SecurityFiltersAndHandlersTest {

    private JsonMapper jsonMapper;
    private JwtTokenValidator jwtTokenValidator;
    private RestAuthenticationEntryPoint entryPoint;
    private RestAccessDeniedHandler accessDeniedHandler;
    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        jsonMapper = JsonMapper.builder().build();
        jwtTokenValidator = mock(JwtTokenValidator.class);
        entryPoint = new RestAuthenticationEntryPoint(jsonMapper);
        accessDeniedHandler = new RestAccessDeniedHandler(jsonMapper);
        filter = new JwtAuthenticationFilter(jwtTokenValidator, entryPoint);
        SecurityContextHolder.clearContext();
        MDC.clear();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        MDC.clear();
    }

    @Test
    void jwtFilter_withoutAuthorizationHeader_continuesChainUnauthenticated() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/actuator/health");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean invoked = new AtomicBoolean(false);

        FilterChain chain = (req, res) -> invoked.set(true);

        filter.doFilter(request, response, chain);

        assertTrue(invoked.get());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void jwtFilter_withValidBearerToken_setsSecurityContext() throws Exception {
        when(jwtTokenValidator.validate("valid-token"))
                .thenReturn(new JwtTokenValidator.DecodedPrincipal("gym-crm-service", "SERVICE"));

        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/workloads");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer valid-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean invoked = new AtomicBoolean(false);

        FilterChain chain = (req, res) -> {
            invoked.set(true);
            assertNotNull(SecurityContextHolder.getContext().getAuthentication());
            assertEquals("gym-crm-service", SecurityContextHolder.getContext().getAuthentication().getName());
        };

        filter.doFilter(request, response, chain);

        assertTrue(invoked.get());
    }

    @Test
    void jwtFilter_withRejectedToken_clearsContextAndReturnsUnauthorizedJson() throws Exception {
        MDC.put(GlobalExceptionHandler.MDC_TRANSACTION_ID, "tx-jwt-err");
        when(jwtTokenValidator.validate("bad-token"))
                .thenThrow(new IllegalArgumentException("Invalid or expired JWT token"));

        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/workloads");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer bad-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean invoked = new AtomicBoolean(false);

        FilterChain chain = (req, res) -> invoked.set(true);

        filter.doFilter(request, response, chain);

        assertFalse(invoked.get());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertEquals(401, response.getStatus());
        assertEquals("Bearer", response.getHeader(HttpHeaders.WWW_AUTHENTICATE));
        assertEquals(MediaType.APPLICATION_JSON_VALUE, response.getContentType());

        JsonNode json = jsonMapper.readTree(response.getContentAsString());
        assertEquals(401, json.get("status").asInt());
        assertEquals("Invalid or expired JWT token", json.get("message").asString());
        assertEquals("tx-jwt-err", json.get("transactionId").asString());
    }

    @Test
    void entryPoint_withNullExceptionMessage_usesDefaultMessage() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/workloads/John.Doe");
        MockHttpServletResponse response = new MockHttpServletResponse();

        entryPoint.commence(request, response, new BadCredentialsException(null));

        assertEquals(401, response.getStatus());
        JsonNode json = jsonMapper.readTree(response.getContentAsString());
        assertEquals("Authentication required", json.get("message").asString());
    }

    @Test
    void accessDeniedHandler_writesForbiddenJsonWithTransactionId() throws Exception {
        MDC.put(GlobalExceptionHandler.MDC_TRANSACTION_ID, "tx-403");
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/workloads/John.Doe");
        MockHttpServletResponse response = new MockHttpServletResponse();

        accessDeniedHandler.handle(request, response, new AccessDeniedException("Forbidden resource"));

        assertEquals(403, response.getStatus());
        assertEquals(MediaType.APPLICATION_JSON_VALUE, response.getContentType());
        JsonNode json = jsonMapper.readTree(response.getContentAsString());
        assertEquals(403, json.get("status").asInt());
        assertEquals("Forbidden resource", json.get("message").asString());
        assertEquals("tx-403", json.get("transactionId").asString());
    }
}
