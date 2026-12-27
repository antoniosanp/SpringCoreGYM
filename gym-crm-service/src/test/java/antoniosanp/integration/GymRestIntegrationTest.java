package antoniosanp.integration;

import antoniosanp.client.TrainerWorkloadClient;
import antoniosanp.client.dto.TrainerWorkloadRequest;
import antoniosanp.client.dto.WorkloadActionType;
import antoniosanp.domain.RevokedToken;
import antoniosanp.domain.TokenType;
import antoniosanp.domain.User;
import antoniosanp.dto.response.AuthTokenResponse;
import antoniosanp.dto.response.RegistrationResponse;
import antoniosanp.repository.RevokedTokenRepository;
import antoniosanp.repository.UserRepository;
import antoniosanp.security.JwtLogoutHandler;
import antoniosanp.service.TokenBlacklistService;
import antoniosanp.web.TransactionLoggingFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import tools.jackson.databind.json.JsonMapper;

import javax.sql.DataSource;
import java.time.Instant;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GymRestIntegrationTest {

    @SuppressWarnings("resource")
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("gym_crm_test")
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
                () -> "testcontainers-hs256-signing-secret-key-min-32-bytes-long-2026");
        registry.add("gym.security.cors.allowed-origins",
                () -> "http://localhost:3000,http://localhost:4200");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RevokedTokenRepository revokedTokenRepository;

    @Autowired
    private TokenBlacklistService tokenBlacklistService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JsonMapper jsonMapper;

    @MockitoBean
    private TrainerWorkloadClient trainerWorkloadClient;

    @BeforeEach
    void setUp() {
        reset(trainerWorkloadClient);
        SecurityContextHolder.clearContext();
        TestSecurityContextHolder.clearContext();
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.execute(
                "TRUNCATE TABLE revoked_tokens, trainings, trainee_trainer, trainees, trainers, users RESTART IDENTITY CASCADE"
        );
    }

    @Test
    void openApiDocsAndConstantTrainingTypes_shouldExposeBearerSchemeAndEnforceJwtAuth() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists())
                .andExpect(jsonPath("$.info.title").value("Gym CRM REST API"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"))
                .andExpect(jsonPath("$.paths['/api/v1/auth/logout']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/trainees']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/trainers']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/trainings']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/training-types']").exists());

        mockMvc.perform(get("/api/v1/training-types"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"));

        RegistrationResponse trainee = registerTrainee("John", "Smith", "1998-05-15", "123 Main St");
        assertNotNull(trainee.accessToken());
        assertNotNull(trainee.refreshToken());

        mockMvc.perform(get("/api/v1/training-types")
                        .header(HttpHeaders.AUTHORIZATION, bearer(trainee.accessToken()))
                        .header(TransactionLoggingFilter.HEADER_TRANSACTION_ID, "tx-catalog-1"))
                .andExpect(status().isOk())
                .andExpect(header().string(TransactionLoggingFilter.HEADER_TRANSACTION_ID, "tx-catalog-1"))
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[0].trainingType").value("FITNESS"));
    }

    @Test
    void fullAuthBcryptHashingProfileUpdateStatusAndReadOnlySpecializationFlow_shouldPersistInPostgres() throws Exception {
        RegistrationResponse firstTrainee = registerTrainee("John", "Smith", "1998-05-15", "123 Main St");
        RegistrationResponse secondTrainee = registerTrainee("John", "Smith", "2000-08-20", "456 Oak St");

        assertEquals("John.Smith", firstTrainee.username());
        assertEquals("John.Smith1", secondTrainee.username());
        assertEquals(10, firstTrainee.password().length());

        User storedUser = userRepository.findByUsername(firstTrainee.username()).orElseThrow();
        assertNotEquals(firstTrainee.password(), storedUser.getPassword());
        assertEquals(60, storedUser.getPassword().length());
        assertTrue(storedUser.getPassword().startsWith("$2a$"));
        assertTrue(passwordEncoder.matches(firstTrainee.password(), storedUser.getPassword()));

        // Login
        AuthTokenResponse loginTokens = login(firstTrainee.username(), firstTrainee.password());
        assertNotNull(loginTokens.accessToken());
        assertNotNull(loginTokens.refreshToken());
        assertEquals("Bearer", loginTokens.tokenType());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "%s",
                                  "password": "WrongPassword"
                                }
                                """.formatted(firstTrainee.username())))
                .andExpect(status().isUnauthorized());

        // Change Password
        String newPass = "UpdatedPass123";
        String changeBody = """
                {
                  "username": "%s",
                  "oldPassword": "%s",
                  "newPassword": "%s"
                }
                """.formatted(firstTrainee.username(), firstTrainee.password(), newPass);

        mockMvc.perform(put("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(changeBody))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/v1/auth/login")
                        .header(HttpHeaders.AUTHORIZATION, bearer(secondTrainee.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(changeBody))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/auth/login")
                        .header(HttpHeaders.AUTHORIZATION, bearer(loginTokens.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(changeBody))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "%s",
                                  "password": "%s"
                                }
                                """.formatted(firstTrainee.username(), firstTrainee.password())))
                .andExpect(status().isUnauthorized());

        AuthTokenResponse reloginTokens = login(firstTrainee.username(), newPass);

        mockMvc.perform(get("/api/v1/trainees/" + firstTrainee.username())
                        .header(HttpHeaders.AUTHORIZATION, bearer(secondTrainee.accessToken())))
                .andExpect(status().isForbidden());

        // Trainee Profile & Status
        mockMvc.perform(put("/api/v1/trainees/" + firstTrainee.username())
                        .header(HttpHeaders.AUTHORIZATION, bearer(reloginTokens.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "John.Smith",
                                  "firstName": "Johnny",
                                  "lastName": "Smithson",
                                  "dateOfBirth": "1998-05-15",
                                  "address": "789 Pine Rd",
                                  "isActive": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Johnny"))
                .andExpect(jsonPath("$.address").value("789 Pine Rd"));

        mockMvc.perform(patch("/api/v1/trainees/" + firstTrainee.username() + "/status")
                        .header(HttpHeaders.AUTHORIZATION, bearer(reloginTokens.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\": true}"))
                .andExpect(status().isConflict());

        mockMvc.perform(patch("/api/v1/trainees/" + firstTrainee.username() + "/status")
                        .header(HttpHeaders.AUTHORIZATION, bearer(reloginTokens.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\": false}"))
                .andExpect(status().isOk());

        // Trainer Profile & Status
        RegistrationResponse trainer = registerTrainer("Michael", "Brown", "FITNESS");

        mockMvc.perform(get("/api/v1/trainers/" + trainer.username())
                        .header(HttpHeaders.AUTHORIZATION, bearer(trainer.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.specialization").value("FITNESS"));

        mockMvc.perform(put("/api/v1/trainers/" + trainer.username())
                        .header(HttpHeaders.AUTHORIZATION, bearer(trainer.accessToken()))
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
                .andExpect(jsonPath("$.message", containsString("read-only")));

        mockMvc.perform(put("/api/v1/trainers/" + trainer.username())
                        .header(HttpHeaders.AUTHORIZATION, bearer(trainer.accessToken()))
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
                .andExpect(jsonPath("$.firstName").value("Mike"))
                .andExpect(jsonPath("$.specialization").value("FITNESS"));

        mockMvc.perform(patch("/api/v1/trainers/" + trainer.username() + "/status")
                        .header(HttpHeaders.AUTHORIZATION, bearer(trainer.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\": false}"))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/trainers/" + trainer.username() + "/status")
                        .header(HttpHeaders.AUTHORIZATION, bearer(trainer.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\": false}"))
                .andExpect(status().isConflict());
    }

    @Test
    void trainerAssignmentsTrainingsFilteringAndHardDeleteCascade_shouldWorkEndToEnd() throws Exception {
        RegistrationResponse trainee = registerTrainee("Elena", "Rios", "1999-01-01", "Ocean Dr");
        RegistrationResponse activeFitness = registerTrainer("Mike", "Ross", "FITNESS");
        RegistrationResponse activeYoga = registerTrainer("Sara", "Lee", "YOGA");
        RegistrationResponse inactiveZumba = registerTrainer("Carlos", "Diaz", "ZUMBA");

        mockMvc.perform(patch("/api/v1/trainers/" + inactiveZumba.username() + "/status")
                        .header(HttpHeaders.AUTHORIZATION, bearer(inactiveZumba.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\": false}"))
                .andExpect(status().isOk());

        String traineeAuth = bearer(trainee.accessToken());

        // Trainer Assignments
        mockMvc.perform(put("/api/v1/trainees/" + trainee.username() + "/trainers")
                        .header(HttpHeaders.AUTHORIZATION, traineeAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "traineeUsername": "%s",
                                  "trainerUsernames": ["%s"]
                                }
                                """.formatted(trainee.username(), activeFitness.username())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].username").value(activeFitness.username()));

        mockMvc.perform(get("/api/v1/trainees/" + trainee.username() + "/unassigned-trainers")
                        .header(HttpHeaders.AUTHORIZATION, traineeAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].username").value(activeYoga.username()));

        // Trainings
        mockMvc.perform(post("/api/v1/trainings")
                        .header(HttpHeaders.AUTHORIZATION, traineeAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "traineeUsername": "%s",
                                  "trainerUsername": "%s",
                                  "trainingName": "HIIT Blast",
                                  "trainingDate": "2026-03-10",
                                  "trainingDuration": 45
                                }
                                """.formatted(trainee.username(), activeFitness.username())))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/trainings")
                        .header(HttpHeaders.AUTHORIZATION, traineeAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "traineeUsername": "%s",
                                  "trainerUsername": "%s",
                                  "trainingName": "Morning Yoga",
                                  "trainingDate": "2026-04-20",
                                  "trainingDuration": 60
                                }
                                """.formatted(trainee.username(), activeYoga.username())))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/trainees/" + trainee.username() + "/trainings")
                        .header(HttpHeaders.AUTHORIZATION, traineeAuth)
                        .param("periodFrom", "2026-04-01")
                        .param("periodTo", "2026-04-30")
                        .param("trainerName", "Sara Lee")
                        .param("trainingType", "YOGA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].trainingName").value("Morning Yoga"))
                .andExpect(jsonPath("$[0].trainingType").value("YOGA"));

        mockMvc.perform(get("/api/v1/trainees/" + trainee.username() + "/trainings")
                        .header(HttpHeaders.AUTHORIZATION, traineeAuth)
                        .param("periodFrom", "2026-05-01")
                        .param("periodTo", "2026-04-01"))
                .andExpect(status().isBadRequest());

        String trainerAuth = bearer(activeFitness.accessToken());
        mockMvc.perform(get("/api/v1/trainers/" + activeFitness.username() + "/trainings")
                        .header(HttpHeaders.AUTHORIZATION, trainerAuth)
                        .param("traineeName", "Elena"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].trainingName").value("HIIT Blast"))
                .andExpect(jsonPath("$[0].traineeName").value("Elena Rios"));

        // Trainee Cascade Delete
        mockMvc.perform(delete("/api/v1/trainees/" + trainee.username())
                        .header(HttpHeaders.AUTHORIZATION, traineeAuth))
                .andExpect(status().isOk());

        verify(trainerWorkloadClient).updateWorkload(argThat((TrainerWorkloadRequest req) ->
                req.actionType() == WorkloadActionType.ADD
                        && req.trainerUsername().equals(activeFitness.username())
                        && req.trainingDuration() == 45));
        verify(trainerWorkloadClient).updateWorkload(argThat((TrainerWorkloadRequest req) ->
                req.actionType() == WorkloadActionType.ADD
                        && req.trainerUsername().equals(activeYoga.username())
                        && req.trainingDuration() == 60));
        verify(trainerWorkloadClient).updateWorkload(argThat((TrainerWorkloadRequest req) ->
                req.actionType() == WorkloadActionType.DELETE
                        && req.trainerUsername().equals(activeFitness.username())
                        && req.trainingDuration() == 45));
        verify(trainerWorkloadClient).updateWorkload(argThat((TrainerWorkloadRequest req) ->
                req.actionType() == WorkloadActionType.DELETE
                        && req.trainerUsername().equals(activeYoga.username())
                        && req.trainingDuration() == 60));

        assertTrue(userRepository.findByUsername(trainee.username()).isEmpty());

        mockMvc.perform(get("/api/v1/training-types")
                        .header(HttpHeaders.AUTHORIZATION, traineeAuth))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/trainers/" + activeFitness.username() + "/trainings")
                        .header(HttpHeaders.AUTHORIZATION, trainerAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/v1/trainers/" + activeFitness.username())
                        .header(HttpHeaders.AUTHORIZATION, trainerAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Mike"));
    }

    @Test
    void jwtRefreshRotationLogoutBlacklistBruteForceAndCors_shouldWorkEndToEndInPostgres() throws Exception {
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        Integer appliedMigrations = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE success = true",
                Integer.class
        );
        assertEquals(2, appliedMigrations);

        mockMvc.perform(options("/api/v1/trainees")
                        .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization,Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, containsString("Authorization")));

        RegistrationResponse registered = registerTrainee("Ana", "Torres", "1996-09-10", "Calle 10");

        mockMvc.perform(get("/api/v1/training-types")
                        .header(HttpHeaders.AUTHORIZATION, bearer(registered.refreshToken())))
                .andExpect(status().isUnauthorized());

        MvcResult refreshResult = mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\": \"%s\"}".formatted(registered.refreshToken())))
                .andExpect(status().isOk())
                .andExpect(header().exists(HttpHeaders.AUTHORIZATION))
                .andReturn();

        AuthTokenResponse rotated = jsonMapper.readValue(
                refreshResult.getResponse().getContentAsString(),
                AuthTokenResponse.class
        );
        assertNotEquals(registered.accessToken(), rotated.accessToken());
        assertNotEquals(registered.refreshToken(), rotated.refreshToken());
        assertEquals(1L, revokedTokenRepository.count());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\": \"%s\"}".formatted(registered.refreshToken())))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/logout"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, bearer(rotated.accessToken()))
                        .header(JwtLogoutHandler.HEADER_REFRESH_TOKEN, rotated.refreshToken()))
                .andExpect(status().isOk());

        assertEquals(3L, revokedTokenRepository.count());

        mockMvc.perform(get("/api/v1/trainees/" + registered.username())
                        .header(HttpHeaders.AUTHORIZATION, bearer(rotated.accessToken())))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\": \"%s\"}".formatted(rotated.refreshToken())))
                .andExpect(status().isUnauthorized());

        revokedTokenRepository.save(new RevokedToken(
                null,
                "expired-jti-test",
                registered.username(),
                TokenType.ACCESS,
                Instant.now().minusSeconds(60),
                Instant.now().minusSeconds(120)
        ));
        assertEquals(4L, revokedTokenRepository.count());
        int purged = tokenBlacklistService.purgeExpiredTokens();
        assertEquals(1, purged);
        assertEquals(3L, revokedTokenRepository.count());

        RegistrationResponse targetUser = registerTrainer("Diego", "Luna", "RESISTANCE");
        String wrongLoginJson = """
                {
                  "username": "%s",
                  "password": "WrongPassword!"
                }
                """.formatted(targetUser.username());

        for (int attempt = 1; attempt <= 3; attempt++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(wrongLoginJson))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "%s",
                                  "password": "%s"
                                }
                                """.formatted(targetUser.username(), targetUser.password())))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER));
    }

    @Test
    void actuatorHealthAndPrometheusMetrics_shouldBeOpenAndExposeCustomHealthAndBusinessMetrics() throws Exception {
        // Health Check
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components.db.status").value("UP"))
                .andExpect(jsonPath("$.components.trainingTypeCatalog.status").value("UP"))
                .andExpect(jsonPath("$.components.trainingTypeCatalog.details.catalogSize").value(5))
                .andExpect(jsonPath("$.components.gymDomain.status").value("UP"))
                .andExpect(jsonPath("$.components.jvmMemory.status").value("UP"));

        // Business Activity
        RegistrationResponse trainee = registerTrainee("Carlos", "Mendez", "1997-04-12", "Av Reforma");
        RegistrationResponse trainer = registerTrainer("Laura", "Gomez", "YOGA");

        login(trainee.username(), trainee.password());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "%s",
                                  "password": "InvalidPass"
                                }
                                """.formatted(trainee.username())))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/trainings")
                        .header(HttpHeaders.AUTHORIZATION, bearer(trainee.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "traineeUsername": "%s",
                                  "trainerUsername": "%s",
                                  "trainingName": "Vinyasa Flow",
                                  "trainingDate": "2026-07-10",
                                  "trainingDuration": 50
                                }
                                """.formatted(trainee.username(), trainer.username())))
                .andExpect(status().isOk());

        // Updated Domain Health
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.gymDomain.details.activeTrainees").value(1))
                .andExpect(jsonPath("$.components.gymDomain.details.activeTrainers").value(1))
                .andExpect(jsonPath("$.components.gymDomain.details.totalTrainings").value(1));

        // Prometheus Metrics
        mockMvc.perform(get("/actuator/prometheus"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("gym_users_registered_total")))
                .andExpect(content().string(containsString("role=\"trainee\"")))
                .andExpect(content().string(containsString("role=\"trainer\"")))
                .andExpect(content().string(containsString("gym_auth_login_attempts_total")))
                .andExpect(content().string(containsString("outcome=\"success\"")))
                .andExpect(content().string(containsString("outcome=\"failure\"")))
                .andExpect(content().string(containsString("gym_trainings_scheduled_total")))
                .andExpect(content().string(containsString("type=\"YOGA\"")))
                .andExpect(content().string(containsString("gym_trainings_creation_duration_seconds_count")))
                .andExpect(content().string(containsString("gym_trainings_duration_minutes_sum")))
                .andExpect(content().string(containsString("gym_trainees_active")))
                .andExpect(content().string(containsString("gym_trainers_active")))
                .andExpect(content().string(containsString("environment=\"test\"")));
    }

    private RegistrationResponse registerTrainee(String first, String last, String dob, String address) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/trainees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "%s",
                                  "lastName": "%s",
                                  "dateOfBirth": "%s",
                                  "address": "%s"
                                }
                                """.formatted(first, last, dob, address)))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(header().exists(HttpHeaders.AUTHORIZATION))
                .andReturn();
        return jsonMapper.readValue(result.getResponse().getContentAsString(), RegistrationResponse.class);
    }

    private RegistrationResponse registerTrainer(String first, String last, String specialization) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/trainers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "%s",
                                  "lastName": "%s",
                                  "specialization": "%s"
                                }
                                """.formatted(first, last, specialization)))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(header().exists(HttpHeaders.AUTHORIZATION))
                .andReturn();
        return jsonMapper.readValue(result.getResponse().getContentAsString(), RegistrationResponse.class);
    }

    private AuthTokenResponse login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "%s",
                                  "password": "%s"
                                }
                                """.formatted(username, password)))
                .andExpect(status().isOk())
                .andExpect(header().exists(HttpHeaders.AUTHORIZATION))
                .andReturn();
        return jsonMapper.readValue(result.getResponse().getContentAsString(), AuthTokenResponse.class);
    }

    private String bearer(String accessToken) {
        return "Bearer " + accessToken;
    }
}
