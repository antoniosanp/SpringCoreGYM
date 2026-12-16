package antoniosanp.integration;

import antoniosanp.dto.response.RegistrationResponse;
import antoniosanp.repository.UserRepository;
import antoniosanp.web.AuthInterceptor;
import antoniosanp.web.TransactionLoggingFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import tools.jackson.databind.json.JsonMapper;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.*;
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
            .withPassword("gym_password")
            .withInitScript("db/init.sql");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void registerDatabaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", POSTGRES::getDriverClassName);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JsonMapper jsonMapper;

    @BeforeEach
    void setUp() {
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.execute("TRUNCATE TABLE trainings, trainee_trainer, trainees, trainers, users RESTART IDENTITY CASCADE");
    }

    @Test
    void openApiDocsAndConstantTrainingTypes_shouldBeAccessible() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists())
                .andExpect(jsonPath("$.info.title").value("Gym CRM REST API"))
                .andExpect(jsonPath("$.paths['/api/v1/trainees']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/trainers']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/trainings']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/training-types']").exists());

        mockMvc.perform(get("/api/v1/training-types"))
                .andExpect(status().isUnauthorized());

        RegistrationResponse trainee = registerTrainee("John", "Smith", "1998-05-15", "123 Main St");

        mockMvc.perform(get("/api/v1/training-types")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth(trainee.username(), trainee.password()))
                        .header(TransactionLoggingFilter.HEADER_TRANSACTION_ID, "tx-catalog-1"))
                .andExpect(status().isOk())
                .andExpect(header().string(TransactionLoggingFilter.HEADER_TRANSACTION_ID, "tx-catalog-1"))
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[0].trainingType").value("FITNESS"));
    }

    @Test
    void fullAuthProfileUpdateStatusAndReadOnlySpecializationFlow_shouldPersistInPostgres() throws Exception {
        RegistrationResponse firstTrainee = registerTrainee("John", "Smith", "1998-05-15", "123 Main St");
        RegistrationResponse secondTrainee = registerTrainee("John", "Smith", "2000-08-20", "456 Oak St");

        assertEquals("John.Smith", firstTrainee.username());
        assertEquals("John.Smith1", secondTrainee.username());
        assertEquals(10, firstTrainee.password().length());

        // Login
        mockMvc.perform(get("/api/v1/auth/login")
                        .param("username", firstTrainee.username())
                        .param("password", firstTrainee.password()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/auth/login")
                        .param("username", firstTrainee.username())
                        .param("password", "WrongPassword"))
                .andExpect(status().isUnauthorized());

        // Change Password
        String newPass = "UpdatedPass123";
        mockMvc.perform(put("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "%s",
                                  "oldPassword": "%s",
                                  "newPassword": "%s"
                                }
                                """.formatted(firstTrainee.username(), firstTrainee.password(), newPass)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/trainees/" + firstTrainee.username())
                        .header(HttpHeaders.AUTHORIZATION, basicAuth(firstTrainee.username(), firstTrainee.password())))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/trainees/" + firstTrainee.username())
                        .header(HttpHeaders.AUTHORIZATION, basicAuth(secondTrainee.username(), secondTrainee.password())))
                .andExpect(status().isForbidden());

        // Trainee Profile & Status
        mockMvc.perform(put("/api/v1/trainees/" + firstTrainee.username())
                        .header(AuthInterceptor.HEADER_USERNAME, firstTrainee.username())
                        .header(AuthInterceptor.HEADER_PASSWORD, newPass)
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
                        .header(HttpHeaders.AUTHORIZATION, basicAuth(firstTrainee.username(), newPass))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\": true}"))
                .andExpect(status().isConflict());

        mockMvc.perform(patch("/api/v1/trainees/" + firstTrainee.username() + "/status")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth(firstTrainee.username(), newPass))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\": false}"))
                .andExpect(status().isOk());

        // Trainer Profile & Status
        RegistrationResponse trainer = registerTrainer("Michael", "Brown", "FITNESS");

        mockMvc.perform(get("/api/v1/trainers/" + trainer.username())
                        .header(HttpHeaders.AUTHORIZATION, basicAuth(trainer.username(), trainer.password())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.specialization").value("FITNESS"));

        mockMvc.perform(put("/api/v1/trainers/" + trainer.username())
                        .header(HttpHeaders.AUTHORIZATION, basicAuth(trainer.username(), trainer.password()))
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
                        .header(HttpHeaders.AUTHORIZATION, basicAuth(trainer.username(), trainer.password()))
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
                        .header(HttpHeaders.AUTHORIZATION, basicAuth(trainer.username(), trainer.password()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\": false}"))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/trainers/" + trainer.username() + "/status")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth(trainer.username(), trainer.password()))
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
                        .header(HttpHeaders.AUTHORIZATION, basicAuth(inactiveZumba.username(), inactiveZumba.password()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\": false}"))
                .andExpect(status().isOk());

        String traineeAuth = basicAuth(trainee.username(), trainee.password());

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

        String trainerAuth = basicAuth(activeFitness.username(), activeFitness.password());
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

        assertTrue(userRepository.findByUsername(trainee.username()).isEmpty());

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

        mockMvc.perform(get("/api/v1/auth/login")
                        .param("username", trainee.username())
                        .param("password", trainee.password()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/auth/login")
                        .param("username", trainee.username())
                        .param("password", "InvalidPass"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/trainings")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth(trainee.username(), trainee.password()))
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
                .andReturn();
        return jsonMapper.readValue(result.getResponse().getContentAsString(), RegistrationResponse.class);
    }

    private String basicAuth(String username, String password) {
        String token = Base64.getEncoder().encodeToString((username + ":" + password).getBytes(StandardCharsets.UTF_8));
        return "Basic " + token;
    }
}
