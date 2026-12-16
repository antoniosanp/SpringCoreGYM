package antoniosanp.controller;

import antoniosanp.dto.response.RegistrationResponse;
import antoniosanp.dto.response.TraineeSummaryResponse;
import antoniosanp.dto.response.TrainerProfileResponse;
import antoniosanp.dto.response.TrainerTrainingResponse;
import antoniosanp.dto.response.UpdateTrainerResponse;
import antoniosanp.exception.GlobalExceptionHandler;
import antoniosanp.exception.InvalidStateException;
import antoniosanp.exception.ValidationException;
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
import antoniosanp.service.AuthService;
import antoniosanp.service.TrainerService;
import antoniosanp.service.TrainingService;
import tools.jackson.databind.json.JsonMapper;
import antoniosanp.web.AuthInterceptor;
import antoniosanp.web.TransactionLoggingFilter;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class TrainerControllerTest {

    @Mock
    private TrainerService trainerService;

    @Mock
    private TrainingService trainingService;

    @Mock
    private AuthService authService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders.standaloneSetup(new TrainerController(trainerService, trainingService, authService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new JacksonJsonHttpMessageConverter(JsonMapper.builder().build()))
                .setValidator(validator)
                .addInterceptors(new AuthInterceptor(authService))
                .addFilters(new TransactionLoggingFilter())
                .build();
    }

    @Test
    void register_shouldReturn201AndValidateRequiredFields() throws Exception {
        when(trainerService.register(any()))
                .thenReturn(new RegistrationResponse("Michael.Brown", "Xy98Za76Bc"));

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
                .andExpect(jsonPath("$.username").value("Michael.Brown"));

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
                        .header(HttpHeaders.AUTHORIZATION, basicAuth("Michael.Brown", "Pass123456")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.specialization").value("FITNESS"))
                .andExpect(jsonPath("$.trainees[0].username").value("John.Smith"));

        when(trainerService.updateProfile(eq("Michael.Brown"), any())).thenReturn(new UpdateTrainerResponse(
                "Michael.Brown", "Mike", "Brown", "FITNESS", true, List.of()
        ));

        mockMvc.perform(put("/api/v1/trainers/Michael.Brown")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth("Michael.Brown", "Pass123456"))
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
                        .header(HttpHeaders.AUTHORIZATION, basicAuth("Michael.Brown", "Pass123456"))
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
                        .header(HttpHeaders.AUTHORIZATION, basicAuth("Michael.Brown", "Pass123456"))
                        .param("periodFrom", "2026-01-01")
                        .param("traineeName", "John"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].traineeName").value("John Smith"));

        doThrow(new InvalidStateException("Trainer is already inactive"))
                .when(trainerService).updateActivationStatus(eq("Michael.Brown"), any());

        mockMvc.perform(patch("/api/v1/trainers/Michael.Brown/status")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth("Michael.Brown", "Pass123456"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\": false}"))
                .andExpect(status().isConflict());
    }

    private String basicAuth(String username, String password) {
        String token = Base64.getEncoder().encodeToString((username + ":" + password).getBytes(StandardCharsets.UTF_8));
        return "Basic " + token;
    }
}
