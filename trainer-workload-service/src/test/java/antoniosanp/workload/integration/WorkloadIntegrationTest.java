package antoniosanp.workload.integration;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.nimbusds.jose.proc.SecurityContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;

import javax.crypto.spec.SecretKeySpec;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WorkloadIntegrationTest {

    @SuppressWarnings("resource")
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("workload_test")
            .withUsername("gym_user")
            .withPassword("gym_password");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", POSTGRES::getDriverClassName);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("gym.security.jwt.secret",
                () -> "testcontainers-workload-hs256-signing-secret-key-2026");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DataSource dataSource;

    @Value("${gym.security.jwt.secret}")
    private String jwtSecret;

    private JdbcTemplate jdbcTemplate;
    private JwtEncoder encoder;

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.execute(
                "TRUNCATE TABLE monthly_workloads, trainer_workloads RESTART IDENTITY CASCADE"
        );
        SecretKeySpec key = new SecretKeySpec(jwtSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        encoder = new NimbusJwtEncoder(new ImmutableSecret<SecurityContext>(key));
    }

    @Test
    void flywayMigration_shouldApplyInitialSchemaSuccessfully() {
        Integer appliedCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '1' AND success = true",
                Integer.class
        );
        assertEquals(1, appliedCount);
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
