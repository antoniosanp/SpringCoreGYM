package controller;

import exception.AuthenticationException;
import exception.GlobalExceptionHandler;
import exception.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import service.AuthService;
import tools.jackson.databind.json.JsonMapper;
import web.TransactionLoggingFilter;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private AuthService authService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders.standaloneSetup(new AuthController(authService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new JacksonJsonHttpMessageConverter(JsonMapper.builder().build()))
                .setValidator(validator)
                .addFilters(new TransactionLoggingFilter())
                .build();
    }

    @Test
    void login_shouldReturn200WhenValidAnd401WhenInvalidAnd400WhenMissing() throws Exception {
        mockMvc.perform(get("/api/v1/auth/login")
                        .param("username", "John.Smith")
                        .param("password", "Secret1234"))
                .andExpect(status().isOk())
                .andExpect(header().exists(TransactionLoggingFilter.HEADER_TRANSACTION_ID));

        verify(authService).authenticateUser("John.Smith", "Secret1234");

        doThrow(new AuthenticationException("Invalid credentials"))
                .when(authService).authenticateUser("John.Smith", "WrongPass");

        mockMvc.perform(get("/api/v1/auth/login")
                        .param("username", "John.Smith")
                        .param("password", "WrongPass"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().exists(HttpHeaders.WWW_AUTHENTICATE))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.transactionId").isNotEmpty());

        mockMvc.perform(get("/api/v1/auth/login").param("username", "John.Smith"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void changeLogin_shouldReturn200WhenValidAnd400OnStructuralOrBusinessErrors() throws Exception {
        mockMvc.perform(put("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "John.Smith",
                                  "oldPassword": "OldPassword1",
                                  "newPassword": "NewPassword2"
                                }
                                """))
                .andExpect(status().isOk());

        // Structural validation: short newPassword
        mockMvc.perform(put("/api/v1/auth/login")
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

        // Business validation: new equals old
        doThrow(new ValidationException("New password must be different from the old password"))
                .when(authService).changePassword(any());

        mockMvc.perform(put("/api/v1/auth/login")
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
