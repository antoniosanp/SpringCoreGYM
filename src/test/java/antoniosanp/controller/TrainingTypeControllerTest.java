package antoniosanp.controller;

import antoniosanp.domain.TokenType;
import antoniosanp.domain.User;
import antoniosanp.dto.response.TrainingTypeResponse;
import antoniosanp.exception.AuthenticationException;
import antoniosanp.exception.GlobalExceptionHandler;
import antoniosanp.security.DecodedToken;
import antoniosanp.security.GymRole;
import antoniosanp.security.GymUserPrincipal;
import antoniosanp.security.JwtAuthenticationFilter;
import antoniosanp.security.JwtService;
import antoniosanp.security.RestAuthenticationEntryPoint;
import antoniosanp.service.TrainingTypeService;
import antoniosanp.web.TransactionLoggingFilter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class TrainingTypeControllerTest {

    @Mock
    private TrainingTypeService trainingTypeService;

    @Mock
    private JwtService jwtService;

    @Mock
    private UserDetailsService userDetailsService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        JsonMapper jsonMapper = JsonMapper.builder().build();
        RestAuthenticationEntryPoint entryPoint = new RestAuthenticationEntryPoint(jsonMapper);

        mockMvc = MockMvcBuilders.standaloneSetup(new TrainingTypeController(trainingTypeService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new JacksonJsonHttpMessageConverter(jsonMapper))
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
    void getTrainingTypes_shouldRejectInvalidBearerAndReturnCatalogWithValidJwt() throws Exception {
        when(jwtService.validateAccessToken("revoked.jwt"))
                .thenThrow(new AuthenticationException("Access token has been revoked"));

        mockMvc.perform(get("/api/v1/training-types")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer revoked.jwt"))
                .andExpect(status().isUnauthorized());

        Instant now = Instant.parse("2026-12-19T19:35:00Z");
        when(jwtService.validateAccessToken("valid.jwt")).thenReturn(new DecodedToken(
                "jti-1", "John.Smith", GymRole.TRAINEE, TokenType.ACCESS, now, now.plusSeconds(900)
        ));
        when(userDetailsService.loadUserByUsername("John.Smith")).thenReturn(
                GymUserPrincipal.from(new User(1L, "John", "Smith", "John.Smith", "$2a$10$hash", true), GymRole.TRAINEE)
        );
        when(trainingTypeService.getAllTrainingTypes()).thenReturn(List.of(
                new TrainingTypeResponse(1L, "FITNESS"),
                new TrainingTypeResponse(2L, "YOGA")
        ));

        mockMvc.perform(get("/api/v1/training-types")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer valid.jwt"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].trainingTypeId").value(1))
                .andExpect(jsonPath("$[0].trainingType").value("FITNESS"))
                .andExpect(jsonPath("$[1].trainingType").value("YOGA"));
    }
}
