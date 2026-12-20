package antoniosanp.controller;

import antoniosanp.domain.TokenType;
import antoniosanp.domain.User;
import antoniosanp.exception.AuthenticationException;
import antoniosanp.exception.GlobalExceptionHandler;
import antoniosanp.security.DecodedToken;
import antoniosanp.security.GymRole;
import antoniosanp.security.GymUserPrincipal;
import antoniosanp.security.JwtAuthenticationFilter;
import antoniosanp.security.JwtService;
import antoniosanp.security.RestAuthenticationEntryPoint;
import antoniosanp.service.TrainingService;
import antoniosanp.web.TransactionLoggingFilter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class TrainingControllerTest {

    @Mock
    private TrainingService trainingService;

    @Mock
    private JwtService jwtService;

    @Mock
    private UserDetailsService userDetailsService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        JsonMapper jsonMapper = JsonMapper.builder().build();
        RestAuthenticationEntryPoint entryPoint = new RestAuthenticationEntryPoint(jsonMapper);

        mockMvc = MockMvcBuilders.standaloneSetup(new TrainingController(trainingService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new JacksonJsonHttpMessageConverter(jsonMapper))
                .setValidator(validator)
                .addFilters(
                        new TransactionLoggingFilter(),
                        new JwtAuthenticationFilter(jwtService, userDetailsService, entryPoint)
                )
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void addTraining_shouldRejectInvalidBearerValidateInputAndReturn200() throws Exception {
        String body = """
                {
                  "traineeUsername": "John.Smith",
                  "trainerUsername": "Michael.Brown",
                  "trainingName": "HIIT Blast",
                  "trainingDate": "2026-06-15",
                  "trainingDuration": 60
                }
                """;

        when(jwtService.validateAccessToken("bad.jwt"))
                .thenThrow(new AuthenticationException("Invalid or expired JWT token"));

        mockMvc.perform(post("/api/v1/trainings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer bad.jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized());

        Instant now = Instant.parse("2026-12-19T19:35:00Z");
        when(jwtService.validateAccessToken("valid.jwt")).thenReturn(new DecodedToken(
                "jti-1", "John.Smith", GymRole.TRAINEE, TokenType.ACCESS, now, now.plusSeconds(900)
        ));
        when(userDetailsService.loadUserByUsername("John.Smith")).thenReturn(
                GymUserPrincipal.from(new User(1L, "John", "Smith", "John.Smith", "$2a$10$hash", true), GymRole.TRAINEE)
        );

        mockMvc.perform(post("/api/v1/trainings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer valid.jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());

        verify(trainingService).addTraining(any());

        mockMvc.perform(post("/api/v1/trainings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer valid.jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "traineeUsername": "John.Smith",
                                  "trainerUsername": "Michael.Brown",
                                  "trainingName": "HIIT Blast",
                                  "trainingDate": "2026-06-15",
                                  "trainingDuration": 0
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.trainingDuration").exists());
    }
}
