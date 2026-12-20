package antoniosanp.controller;

import antoniosanp.dto.response.RegistrationResponse;
import antoniosanp.dto.response.TraineeSummaryResponse;
import antoniosanp.dto.response.TrainerProfileResponse;
import antoniosanp.dto.response.TrainerTrainingResponse;
import antoniosanp.dto.response.UpdateTrainerResponse;
import antoniosanp.exception.GlobalExceptionHandler;
import antoniosanp.exception.InvalidStateException;
import antoniosanp.exception.ValidationException;
import antoniosanp.security.GymRole;
import antoniosanp.security.JwtService;
import antoniosanp.security.TokenPair;
import antoniosanp.service.AuthService;
import antoniosanp.service.TrainerService;
import antoniosanp.service.TrainingService;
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
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class TrainerControllerTest {

    private static final Instant NOW = Instant.parse("2026-12-19T19:35:00Z");

    @Mock
    private TrainerService trainerService;

    @Mock
    private TrainingService trainingService;

    @Mock
    private AuthService authService;

    @Mock
    private JwtService jwtService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders.standaloneSetup(
                        new TrainerController(trainerService, trainingService, authService, jwtService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new JacksonJsonHttpMessageConverter(JsonMapper.builder().build()))
                .setValidator(validator)
                .addFilters(new TransactionLoggingFilter())
                .build();
    }

    @Test
    void register_shouldReturn201WithBearerTokensAndValidateRequiredFields() throws Exception {
        when(trainerService.register(any()))
                .thenReturn(new RegistrationResponse("Michael.Brown", "Xy98Za76Bc"));
        when(jwtService.issueTokenPair("Michael.Brown", GymRole.TRAINER))
                .thenReturn(new TokenPair("trainer.acc.jwt", "trainer.ref.jwt", NOW.plusSeconds(900), NOW.plusSeconds(86_400)));

        mockMvc.perform(post("/api/v1/trainers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Michael",
                                  "lastName": "Brown",
                                  "specialization": "FITNESS"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/v1/trainers/Michael.Brown"))
                .andExpect(header().string(HttpHeaders.AUTHORIZATION, "Bearer trainer.acc.jwt"))
                .andExpect(jsonPath("$.username").value("Michael.Brown"))
                .andExpect(jsonPath("$.password").value("Xy98Za76Bc"))
                .andExpect(jsonPath("$.accessToken").value("trainer.acc.jwt"))
                .andExpect(jsonPath("$.refreshToken").value("trainer.ref.jwt"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"));

        mockMvc.perform(post("/api/v1/trainers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Michael",
                                  "lastName": "Brown",
                                  "specialization": ""
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.specialization").exists());
    }

    @Test
    void getProfileUpdateTrainingsAndStatus_shouldHandleSuccessAndReadOnlySpecialization() throws Exception {
        when(trainerService.getProfile("Michael.Brown")).thenReturn(new TrainerProfileResponse(
                "Michael", "Brown", "FITNESS", true,
                List.of(new TraineeSummaryResponse("John.Smith", "John", "Smith"))
        ));

        mockMvc.perform(get("/api/v1/trainers/Michael.Brown")
                        .principal(auth("Michael.Brown")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.specialization").value("FITNESS"))
                .andExpect(jsonPath("$.trainees[0].username").value("John.Smith"));

        verify(authService).verifyOwner("Michael.Brown", "Michael.Brown");

        when(trainerService.updateProfile(eq("Michael.Brown"), any())).thenReturn(new UpdateTrainerResponse(
                "Michael.Brown", "Mike", "Brown", "FITNESS", true, List.of()
        ));

        mockMvc.perform(put("/api/v1/trainers/Michael.Brown")
                        .principal(auth("Michael.Brown"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "Michael.Brown",
                                  "firstName": "Mike",
                                  "lastName": "Brown",
                                  "specialization": "FITNESS",
                                  "isActive": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Mike"));

        when(trainerService.updateProfile(eq("Michael.Brown"), any()))
                .thenThrow(new ValidationException("Trainer specialization is read-only and cannot be changed"));

        mockMvc.perform(put("/api/v1/trainers/Michael.Brown")
                        .principal(auth("Michael.Brown"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "Michael.Brown",
                                  "firstName": "Mike",
                                  "lastName": "Brown",
                                  "specialization": "YOGA",
                                  "isActive": true
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Trainer specialization is read-only and cannot be changed"));

        when(trainingService.getTrainerTrainings("Michael.Brown", LocalDate.of(2026, 1, 1), null, "John"))
                .thenReturn(List.of(new TrainerTrainingResponse("HIIT", LocalDate.of(2026, 4, 1), "FITNESS", 45, "John Smith")));

        mockMvc.perform(get("/api/v1/trainers/Michael.Brown/trainings")
                        .principal(auth("Michael.Brown"))
                        .param("periodFrom", "2026-01-01")
                        .param("traineeName", "John"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].traineeName").value("John Smith"));

        doThrow(new InvalidStateException("Trainer is already inactive"))
                .when(trainerService).updateActivationStatus(eq("Michael.Brown"), any());

        mockMvc.perform(patch("/api/v1/trainers/Michael.Brown/status")
                        .principal(auth("Michael.Brown"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\": false}"))
                .andExpect(status().isConflict());
    }

    private UsernamePasswordAuthenticationToken auth(String username) {
        return new UsernamePasswordAuthenticationToken(username, null, List.of());
    }
}
