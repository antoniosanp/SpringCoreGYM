package antoniosanp.controller;

import antoniosanp.dto.response.AuthTokenResponse;
import antoniosanp.exception.AccessDeniedException;
import antoniosanp.exception.AccountLockedException;
import antoniosanp.exception.AuthenticationException;
import antoniosanp.exception.GlobalExceptionHandler;
import antoniosanp.exception.ValidationException;
import antoniosanp.security.JwtAuthenticationService;
import antoniosanp.service.AuthService;
import antoniosanp.web.TransactionLoggingFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    private static final Instant NOW = Instant.parse("2026-12-19T19:35:00Z");

    @Mock
    private AuthService authService;

    @Mock
    private JwtAuthenticationService jwtAuthenticationService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders.standaloneSetup(new AuthController(authService, jwtAuthenticationService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new JacksonJsonHttpMessageConverter(JsonMapper.builder().build()))
                .setValidator(validator)
                .addFilters(new TransactionLoggingFilter())
                .build();
    }

    @Test
    void login_shouldReturn200WithBearerTokens401WhenInvalid429WhenLockedAnd400WhenMissing() throws Exception {
        AuthTokenResponse tokenResponse = new AuthTokenResponse(
                "access.jwt.1", "refresh.jwt.1", "Bearer", NOW.plusSeconds(900), NOW.plusSeconds(86_400)
        );
        when(jwtAuthenticationService.login(any())).thenReturn(tokenResponse);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "John.Smith",
                                  "password": "Secret1234"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.AUTHORIZATION, "Bearer access.jwt.1"))
                .andExpect(header().exists(TransactionLoggingFilter.HEADER_TRANSACTION_ID))
                .andExpect(jsonPath("$.accessToken").value("access.jwt.1"))
                .andExpect(jsonPath("$.refreshToken").value("refresh.jwt.1"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"));

        doThrow(new AuthenticationException("Invalid credentials"))
                .when(jwtAuthenticationService).login(any());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "John.Smith",
                                  "password": "WrongPass"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.transactionId").isNotEmpty());

        doThrow(new AccountLockedException("Blocked for 5 minutes", NOW.plusSeconds(300), 300L))
                .when(jwtAuthenticationService).login(any());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "John.Smith",
                                  "password": "WrongPass"
                                }
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "300"))
                .andExpect(jsonPath("$.status").value(429));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"John.Smith\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void refresh_shouldRotateTokensAndMap401Or400OnFailure() throws Exception {
        AuthTokenResponse rotated = new AuthTokenResponse(
                "access.jwt.2", "refresh.jwt.2", "Bearer", NOW.plusSeconds(900), NOW.plusSeconds(86_400)
        );
        when(jwtAuthenticationService.refresh(any())).thenReturn(rotated);

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\": \"refresh.jwt.1\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.AUTHORIZATION, "Bearer access.jwt.2"))
                .andExpect(jsonPath("$.accessToken").value("access.jwt.2"))
                .andExpect(jsonPath("$.refreshToken").value("refresh.jwt.2"));

        when(jwtAuthenticationService.refresh(any()))
                .thenThrow(new AuthenticationException("Refresh token has already been used or revoked"));

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\": \"refresh.jwt.1\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.refreshToken").exists());
    }

    @Test
    void changeLogin_shouldEnforceOwnershipAndReturn200Or403Or400() throws Exception {
        UsernamePasswordAuthenticationToken principal =
                new UsernamePasswordAuthenticationToken("John.Smith", null, List.of());

        mockMvc.perform(put("/api/v1/auth/login")
                        .principal(principal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "John.Smith",
                                  "oldPassword": "OldPassword1",
                                  "newPassword": "NewPassword2"
                                }
                                """))
                .andExpect(status().isOk());

        verify(authService).verifyOwner("John.Smith", "John.Smith");

        doThrow(new AccessDeniedException("Forbidden"))
                .when(authService).verifyOwner("Other.User", "John.Smith");

        mockMvc.perform(put("/api/v1/auth/login")
                        .principal(new UsernamePasswordAuthenticationToken("Other.User", null, List.of()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "John.Smith",
                                  "oldPassword": "OldPassword1",
                                  "newPassword": "NewPassword2"
                                }
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/auth/login")
                        .principal(principal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "John.Smith",
                                  "oldPassword": "OldPassword1",
                                  "newPassword": "123"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.newPassword").exists());

        doThrow(new ValidationException("New password must be different from the old password"))
                .when(authService).changePassword(any());

        mockMvc.perform(put("/api/v1/auth/login")
                        .principal(principal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "John.Smith",
                                  "oldPassword": "SamePassword",
                                  "newPassword": "SamePassword"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("New password must be different from the old password"));
    }
}
