package controller;

import exception.GlobalExceptionHandler;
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
import service.TrainingService;
import tools.jackson.databind.json.JsonMapper;
import web.AuthInterceptor;
import web.TransactionLoggingFilter;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class TrainingControllerTest {

    @Mock
    private TrainingService trainingService;

    @Mock
    private AuthService authService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders.standaloneSetup(new TrainingController(trainingService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new JacksonJsonHttpMessageConverter(JsonMapper.builder().build()))
                .setValidator(validator)
                .addInterceptors(new AuthInterceptor(authService))
                .addFilters(new TransactionLoggingFilter())
                .build();
    }

    @Test
    void addTraining_shouldRequireAuthValidateInputAndReturn200() throws Exception {
        String body = """
                {
                  "traineeUsername": "John.Smith",
                  "trainerUsername": "Michael.Brown",
                  "trainingName": "HIIT Blast",
                  "trainingDate": "2026-06-15",
                  "trainingDuration": 60
                }
                """;

        // Unauthenticated -> 401
        mockMvc.perform(post("/api/v1/trainings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized());

        // Authenticated -> 200
        String token = Base64.getEncoder().encodeToString("John.Smith:Pass123456".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(post("/api/v1/trainings")
                        .header(HttpHeaders.AUTHORIZATION, "Basic " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());

        verify(trainingService).addTraining(any());

        // Non-positive duration -> 400
        mockMvc.perform(post("/api/v1/trainings")
                        .header(HttpHeaders.AUTHORIZATION, "Basic " + token)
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
