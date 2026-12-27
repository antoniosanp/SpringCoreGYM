package antoniosanp.workload.integration;

import antoniosanp.workload.repository.TrainerWorkloadRepository;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.nimbusds.jose.proc.SecurityContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WorkloadIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TrainerWorkloadRepository repository;

    @Value("${gym.security.jwt.secret}")
    private String jwtSecret;

    private JwtEncoder encoder;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        SecretKeySpec key = new SecretKeySpec(jwtSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        encoder = new NimbusJwtEncoder(new ImmutableSecret<SecurityContext>(key));
    }

    @Test
    void fullWorkloadLifecycle_addAccumulateQueryAndDelete() throws Exception {
        String serviceToken = sign("gym-crm-service", "SERVICE");
        String trainerToken = sign("John.Doe", "TRAINER");
        String otherTrainerToken = sign("Jane.Smith", "TRAINER");

        mockMvc.perform(post("/api/v1/workloads")
                        .header("Authorization", "Bearer " + serviceToken)
                        .header("X-Transaction-Id", "tx-int-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload("John.Doe", "2026-03-10", 60, "ADD")))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Transaction-Id", "tx-int-1"));

        mockMvc.perform(post("/api/v1/workloads")
                        .header("Authorization", "Bearer " + serviceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload("John.Doe", "2026-03-20", 30, "ADD")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/workloads/John.Doe")
                        .header("Authorization", "Bearer " + trainerToken)
                        .param("year", "2026")
                        .param("month", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trainerUsername").value("John.Doe"))
                .andExpect(jsonPath("$.trainerStatus").value(true))
                .andExpect(jsonPath("$.years[0].year").value(2026))
                .andExpect(jsonPath("$.years[0].months[0].month").value(3))
                .andExpect(jsonPath("$.years[0].months[0].trainingSummaryDuration").value(90));

        mockMvc.perform(get("/api/v1/workloads/John.Doe")
                        .header("Authorization", "Bearer " + otherTrainerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/workloads")
                        .header("Authorization", "Bearer " + serviceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload("John.Doe", "2026-03-10", 40, "DELETE")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/workloads/John.Doe")
                        .header("Authorization", "Bearer " + serviceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.years[0].months[0].trainingSummaryDuration").value(50));

        mockMvc.perform(post("/api/v1/workloads")
                        .header("Authorization", "Bearer " + serviceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload("John.Doe", "2026-03-20", 50, "DELETE")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/workloads/John.Doe")
                        .header("Authorization", "Bearer " + serviceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.years").isEmpty());
    }

    private String payload(String username, String date, int duration, String action) {
        return """
                {
                  "trainerUsername": "%s",
                  "trainerFirstName": "John",
                  "trainerLastName": "Doe",
                  "isActive": true,
                  "trainingDate": "%s",
                  "trainingDuration": %d,
                  "actionType": "%s"
                }
                """.formatted(username, date, duration, action);
    }

    private String sign(String subject, String role) {
        Instant now = Instant.now();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(subject)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .claim("token_type", "ACCESS")
                .claim("role", role)
                .build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
