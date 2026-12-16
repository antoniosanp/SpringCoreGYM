package antoniosanp.controller;

import antoniosanp.dto.response.TrainingTypeResponse;
import antoniosanp.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import antoniosanp.service.AuthService;
import antoniosanp.service.TrainingTypeService;
import tools.jackson.databind.json.JsonMapper;
import antoniosanp.web.AuthInterceptor;
import antoniosanp.web.TransactionLoggingFilter;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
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
    private AuthService authService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new TrainingTypeController(trainingTypeService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new JacksonJsonHttpMessageConverter(JsonMapper.builder().build()))
                .addInterceptors(new AuthInterceptor(authService))
                .addFilters(new TransactionLoggingFilter())
                .build();
    }

    @Test
    void getTrainingTypes_shouldRequireAuthAndReturnCatalog() throws Exception {
        mockMvc.perform(get("/api/v1/training-types"))
                .andExpect(status().isUnauthorized());

        when(trainingTypeService.getAllTrainingTypes()).thenReturn(List.of(
                new TrainingTypeResponse(1L, "FITNESS"),
                new TrainingTypeResponse(2L, "YOGA")
        ));

        String token = Base64.getEncoder().encodeToString("John.Smith:Pass123456".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(get("/api/v1/training-types")
                        .header(HttpHeaders.AUTHORIZATION, "Basic " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].trainingTypeId").value(1))
                .andExpect(jsonPath("$[0].trainingType").value("FITNESS"))
                .andExpect(jsonPath("$[1].trainingType").value("YOGA"));
    }
}
