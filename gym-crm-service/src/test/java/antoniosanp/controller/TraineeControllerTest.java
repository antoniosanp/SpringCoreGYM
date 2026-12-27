package antoniosanp.controller;

import antoniosanp.dto.response.RegistrationResponse;
import antoniosanp.dto.response.TraineeProfileResponse;
import antoniosanp.dto.response.TraineeTrainingResponse;
import antoniosanp.dto.response.TrainerSummaryResponse;
import antoniosanp.dto.response.UpdateTraineeResponse;
import antoniosanp.exception.AccessDeniedException;
import antoniosanp.exception.EntityNotFoundException;
import antoniosanp.exception.GlobalExceptionHandler;
import antoniosanp.exception.InvalidStateException;
import antoniosanp.security.GymRole;
import antoniosanp.security.JwtService;
import antoniosanp.security.TokenPair;
import antoniosanp.service.AuthService;
import antoniosanp.service.TraineeService;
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
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class TraineeControllerTest {

    private static final Instant NOW = Instant.parse("2026-12-19T19:35:00Z");

    @Mock
    private TraineeService traineeService;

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
                        new TraineeController(traineeService, trainingService, authService, jwtService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new JacksonJsonHttpMessageConverter(JsonMapper.builder().build()))
                .setValidator(validator)
                .addFilters(new TransactionLoggingFilter())
                .build();
    }

    @Test
    void register_shouldBePublicAndReturn201WithLocationBearerHeaderAndTokenPair() throws Exception {
        when(traineeService.register(any()))
                .thenReturn(new RegistrationResponse("John.Smith", "Ab12Cd34Ef"));
        when(jwtService.issueTokenPair("John.Smith", GymRole.TRAINEE))
                .thenReturn(new TokenPair("trainee.acc.jwt", "trainee.ref.jwt", NOW.plusSeconds(900), NOW.plusSeconds(86_400)));

        mockMvc.perform(post("/api/v1/trainees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "John",
                                  "lastName": "Smith",
                                  "dateOfBirth": "1998-05-15",
                                  "address": "123 Main St"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/v1/trainees/John.Smith"))
                .andExpect(header().string(HttpHeaders.AUTHORIZATION, "Bearer trainee.acc.jwt"))
                .andExpect(jsonPath("$.username").value("John.Smith"))
                .andExpect(jsonPath("$.password").value("Ab12Cd34Ef"))
                .andExpect(jsonPath("$.accessToken").value("trainee.acc.jwt"))
                .andExpect(jsonPath("$.refreshToken").value("trainee.ref.jwt"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"));
    }

    @Test
    void register_shouldReturn400WhenRequiredFieldsMissingOrFutureDob() throws Exception {
        mockMvc.perform(post("/api/v1/trainees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "",
                                  "lastName": "Smith",
                                  "dateOfBirth": "2099-01-01"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.firstName").exists())
                .andExpect(jsonPath("$.fieldErrors.dateOfBirth").exists());
    }

    @Test
    void getProfile_shouldEnforcePrincipalOwnerAndReturnProfile() throws Exception {
        when(traineeService.getProfile("John.Smith")).thenReturn(new TraineeProfileResponse(
                "John", "Smith", LocalDate.of(1998, 5, 15), "123 Main St", true,
                List.of(new TrainerSummaryResponse("Michael.Brown", "Michael", "Brown", "FITNESS"))
        ));

        mockMvc.perform(get("/api/v1/trainees/John.Smith")
                        .principal(auth("John.Smith")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("John"))
                .andExpect(jsonPath("$.trainers[0].username").value("Michael.Brown"));

        verify(authService).verifyOwner("John.Smith", "John.Smith");

        doThrow(new AccessDeniedException("Forbidden"))
                .when(authService).verifyOwner("Other.User", "John.Smith");

        mockMvc.perform(get("/api/v1/trainees/John.Smith")
                        .principal(auth("Other.User")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void updateAndDeleteProfile_shouldReturn200() throws Exception {
        when(traineeService.updateProfile(eq("John.Smith"), any())).thenReturn(new UpdateTraineeResponse(
                "John.Smith", "Johnny", "Smith", LocalDate.of(1998, 5, 15), "456 Oak Ave", true, List.of()
        ));

        mockMvc.perform(put("/api/v1/trainees/John.Smith")
                        .principal(auth("John.Smith"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "John.Smith",
                                  "firstName": "Johnny",
                                  "lastName": "Smith",
                                  "dateOfBirth": "1998-05-15",
                                  "address": "456 Oak Ave",
                                  "isActive": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("John.Smith"))
                .andExpect(jsonPath("$.firstName").value("Johnny"));

        mockMvc.perform(delete("/api/v1/trainees/John.Smith")
                        .principal(auth("John.Smith")))
                .andExpect(status().isOk());

        verify(traineeService).deleteProfile("John.Smith");
    }

    @Test
    void unassignedTrainersUpdateTrainersTrainingsAndStatus_shouldWorkAndMapErrors() throws Exception {
        when(traineeService.getUnassignedActiveTrainers("John.Smith")).thenReturn(
                List.of(new TrainerSummaryResponse("Sara.Lee", "Sara", "Lee", "YOGA"))
        );

        mockMvc.perform(get("/api/v1/trainees/John.Smith/unassigned-trainers")
                        .principal(auth("John.Smith")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].specialization").value("YOGA"));

        when(traineeService.updateTrainersList(eq("John.Smith"), any())).thenReturn(
                List.of(new TrainerSummaryResponse("Sara.Lee", "Sara", "Lee", "YOGA"))
        );

        mockMvc.perform(put("/api/v1/trainees/John.Smith/trainers")
                        .principal(auth("John.Smith"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "traineeUsername": "John.Smith",
                                  "trainerUsernames": ["Sara.Lee"]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value("Sara.Lee"));

        when(trainingService.getTraineeTrainings("John.Smith", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), "Sara", "YOGA"))
                .thenReturn(List.of(new TraineeTrainingResponse("Yoga Flow", LocalDate.of(2026, 5, 1), "YOGA", 60, "Sara Lee")));

        mockMvc.perform(get("/api/v1/trainees/John.Smith/trainings")
                        .principal(auth("John.Smith"))
                        .param("periodFrom", "2026-01-01")
                        .param("periodTo", "2026-12-31")
                        .param("trainerName", "Sara")
                        .param("trainingType", "YOGA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].trainingName").value("Yoga Flow"))
                .andExpect(jsonPath("$[0].trainerName").value("Sara Lee"));

        doThrow(new InvalidStateException("Trainee is already active"))
                .when(traineeService).updateActivationStatus(eq("John.Smith"), any());

        mockMvc.perform(patch("/api/v1/trainees/John.Smith/status")
                        .principal(auth("John.Smith"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\": true}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        when(traineeService.getProfile("Ghost")).thenThrow(new EntityNotFoundException("Trainee not found: Ghost"));
        mockMvc.perform(get("/api/v1/trainees/Ghost")
                        .principal(auth("Ghost")))
                .andExpect(status().isNotFound());
    }

    private UsernamePasswordAuthenticationToken auth(String username) {
        return new UsernamePasswordAuthenticationToken(username, null, List.of());
    }
}
