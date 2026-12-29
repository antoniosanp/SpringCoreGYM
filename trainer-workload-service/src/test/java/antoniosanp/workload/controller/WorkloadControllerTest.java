package antoniosanp.workload.controller;

import antoniosanp.workload.dto.MonthSummaryResponse;
import antoniosanp.workload.dto.TrainerWorkloadSummaryResponse;
import antoniosanp.workload.dto.YearSummaryResponse;
import antoniosanp.workload.exception.ResourceNotFoundException;
import antoniosanp.workload.security.JwtTokenValidator;
import antoniosanp.workload.security.RestAccessDeniedHandler;
import antoniosanp.workload.security.RestAuthenticationEntryPoint;
import antoniosanp.workload.security.SecurityConfig;
import antoniosanp.workload.service.WorkloadService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(WorkloadController.class)
@Import({SecurityConfig.class, RestAuthenticationEntryPoint.class, RestAccessDeniedHandler.class})
class WorkloadControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private WorkloadService workloadService;

    @MockitoBean
    private JwtTokenValidator jwtTokenValidator;

    private static final String VALID_BODY = """
            {
              "trainerUsername": "John.Doe",
              "trainerFirstName": "John",
              "trainerLastName": "Doe",
              "isActive": true,
              "trainingDate": "2026-03-15",
              "trainingDuration": 60,
              "actionType": "ADD"
            }
            """;

    @Test
    void updateWorkload_withServiceRole_returnsOk() throws Exception {
        when(jwtTokenValidator.validate("svc-token"))
                .thenReturn(new JwtTokenValidator.DecodedPrincipal("gym-crm-service", "SERVICE"));

        mockMvc.perform(post("/api/v1/workloads")
                        .header("Authorization", "Bearer svc-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isOk());

        verify(workloadService).updateWorkload(any());
    }

    @Test
    void updateWorkload_withTrainerRole_returnsForbidden() throws Exception {
        when(jwtTokenValidator.validate("trainer-token"))
                .thenReturn(new JwtTokenValidator.DecodedPrincipal("John.Doe", "TRAINER"));

        mockMvc.perform(post("/api/v1/workloads")
                        .header("Authorization", "Bearer trainer-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isForbidden());
    }

    @Test
    void updateWorkload_withoutToken_returnsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/workloads")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getSummary_withServiceRole_returnsOk() throws Exception {
        when(jwtTokenValidator.validate("svc-token"))
                .thenReturn(new JwtTokenValidator.DecodedPrincipal("gym-crm-service", "SERVICE"));
        when(workloadService.getSummary("John.Doe", 2026, 3))
                .thenReturn(sampleSummary());

        mockMvc.perform(get("/api/v1/workloads/John.Doe")
                        .header("Authorization", "Bearer svc-token")
                        .param("year", "2026")
                        .param("month", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trainerUsername").value("John.Doe"))
                .andExpect(jsonPath("$.years[0].months[0].trainingSummaryDuration").value(60));
    }

    @Test
    void getSummary_withOwnerTrainerRole_returnsOk() throws Exception {
        when(jwtTokenValidator.validate("trainer-token"))
                .thenReturn(new JwtTokenValidator.DecodedPrincipal("John.Doe", "TRAINER"));
        when(workloadService.getSummary("John.Doe", null, null))
                .thenReturn(sampleSummary());

        mockMvc.perform(get("/api/v1/workloads/John.Doe")
                        .header("Authorization", "Bearer trainer-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trainerUsername").value("John.Doe"));
    }

    @Test
    void getSummary_withOtherTrainerRole_returnsForbidden() throws Exception {
        when(jwtTokenValidator.validate("other-token"))
                .thenReturn(new JwtTokenValidator.DecodedPrincipal("Jane.Smith", "TRAINER"));

        mockMvc.perform(get("/api/v1/workloads/John.Doe")
                        .header("Authorization", "Bearer other-token"))
                .andExpect(status().isForbidden());
    }

    @Test
    void getSummary_withTraineeRole_returnsForbidden() throws Exception {
        when(jwtTokenValidator.validate("trainee-token"))
                .thenReturn(new JwtTokenValidator.DecodedPrincipal("Alice.Brown", "TRAINEE"));

        mockMvc.perform(get("/api/v1/workloads/John.Doe")
                        .header("Authorization", "Bearer trainee-token"))
                .andExpect(status().isForbidden());
    }

    @Test
    void updateWorkload_withInvalidPayload_returnsBadRequest() throws Exception {
        when(jwtTokenValidator.validate("svc-token"))
                .thenReturn(new JwtTokenValidator.DecodedPrincipal("gym-crm-service", "SERVICE"));

        mockMvc.perform(post("/api/v1/workloads")
                        .header("Authorization", "Bearer svc-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors").exists());
    }

    @Test
    void updateWorkload_withMalformedJson_returnsBadRequest() throws Exception {
        when(jwtTokenValidator.validate("svc-token"))
                .thenReturn(new JwtTokenValidator.DecodedPrincipal("gym-crm-service", "SERVICE"));

        mockMvc.perform(post("/api/v1/workloads")
                        .header("Authorization", "Bearer svc-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getSummary_withInvalidMonth_returnsBadRequest() throws Exception {
        when(jwtTokenValidator.validate("svc-token"))
                .thenReturn(new JwtTokenValidator.DecodedPrincipal("gym-crm-service", "SERVICE"));

        mockMvc.perform(get("/api/v1/workloads/John.Doe")
                        .header("Authorization", "Bearer svc-token")
                        .param("month", "13"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.month").exists());
    }

    @Test
    void getSummary_whenTrainerMissing_returnsNotFound() throws Exception {
        when(jwtTokenValidator.validate("svc-token"))
                .thenReturn(new JwtTokenValidator.DecodedPrincipal("gym-crm-service", "SERVICE"));
        when(workloadService.getSummary("Unknown", null, null))
                .thenThrow(new ResourceNotFoundException("Trainer workload not found: Unknown"));

        mockMvc.perform(get("/api/v1/workloads/Unknown")
                        .header("Authorization", "Bearer svc-token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Trainer workload not found: Unknown"));
    }

    private TrainerWorkloadSummaryResponse sampleSummary() {
        return new TrainerWorkloadSummaryResponse(
                "John.Doe",
                "John",
                "Doe",
                true,
                List.of(new YearSummaryResponse(2026, List.of(new MonthSummaryResponse(3, 60))))
        );
    }
}
