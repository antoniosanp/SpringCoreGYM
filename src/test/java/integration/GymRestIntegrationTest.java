package integration;

import config.AppConfig;
import config.OpenApiConfig;
import config.WebMvcConfig;
import dto.response.RegistrationResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.containers.PostgreSQLContainer;
import repository.UserRepository;
import tools.jackson.databind.json.JsonMapper;
import web.AuthInterceptor;
import web.TransactionLoggingFilter;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringJUnitWebConfig({AppConfig.class, WebMvcConfig.class, OpenApiConfig.class})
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
        registry.add("db.url", POSTGRES::getJdbcUrl);
        registry.add("db.username", POSTGRES::getUsername);
        registry.add("db.password", POSTGRES::getPassword);
        registry.add("db.driver", POSTGRES::getDriverClassName);
        registry.add("hibernate.hbm2ddl.auto", () -> "validate");
    }

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JsonMapper jsonMapper;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .addFilters(new TransactionLoggingFilter())
                .build();

        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.execute("TRUNCATE TABLE trainings, trainee_trainer, trainees, trainers, users RESTART IDENTITY CASCADE");
    }

    @Test
    void openApiDocsAndConstantTrainingTypes_shouldBeAccessible() throws Exception {
        // OpenAPI v3 JSON specification is publicly accessible and documents endpoints
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists())
                .andExpect(jsonPath("$.info.title").value("Gym CRM REST API"))
                .andExpect(jsonPath("$.paths['/api/v1/trainees']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/trainers']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/trainings']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/training-types']").exists());

        // Training types require authentication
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

        // Login (#3)
        mockMvc.perform(get("/api/v1/auth/login")
                        .param("username", firstTrainee.username())
                        .param("password", firstTrainee.password()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/auth/login")
                        .param("username", firstTrainee.username())
                        .param("password", "WrongPassword"))
                .andExpect(status().isUnauthorized());

        // Change Login (#4)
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

        // Old password fails, new password succeeds
        mockMvc.perform(get("/api/v1/trainees/" + firstTrainee.username())
                        .header(HttpHeaders.AUTHORIZATION, basicAuth(firstTrainee.username(), firstTrainee.password())))
                .andExpect(status().isUnauthorized());

        // Cross-user access denied (403)
        mockMvc.perform(get("/api/v1/trainees/" + firstTrainee.username())
                        .header(HttpHeaders.AUTHORIZATION, basicAuth(secondTrainee.username(), secondTrainee.password())))
                .andExpect(status().isForbidden());

        // Update Trainee (#6) using X-Username / X-Password fallback headers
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

        // Non-idempotent PATCH status (#15)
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

        // Trainer Registration (#2), Profile (#8), Read-Only Specialization Update (#9), Status (#16)
        RegistrationResponse trainer = registerTrainer("Michael", "Brown", "FITNESS");

        mockMvc.perform(get("/api/v1/trainers/" + trainer.username())
                        .header(HttpHeaders.AUTHORIZATION, basicAuth(trainer.username(), trainer.password())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.specialization").value("FITNESS"));

        // Attempting to change specialization must fail with 400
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

        // Deactivate Carlos so he is excluded from unassigned active trainers
        mockMvc.perform(patch("/api/v1/trainers/" + inactiveZumba.username() + "/status")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth(inactiveZumba.username(), inactiveZumba.password()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\": false}"))
                .andExpect(status().isOk());

        String traineeAuth = basicAuth(trainee.username(), trainee.password());

        // Assign Mike.Ross (#11)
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

        // Unassigned active trainers (#10) -> only Sara.Lee (active, not assigned; Carlos is inactive)
        mockMvc.perform(get("/api/v1/trainees/" + trainee.username() + "/unassigned-trainers")
                        .header(HttpHeaders.AUTHORIZATION, traineeAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].username").value(activeYoga.username()));

        // Add Trainings (#14) — trainingType is automatically derived from trainer's specialization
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

        // Trainee trainings with Criteria filters (#12)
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

        // Invalid date range -> 400
        mockMvc.perform(get("/api/v1/trainees/" + trainee.username() + "/trainings")
                        .header(HttpHeaders.AUTHORIZATION, traineeAuth)
                        .param("periodFrom", "2026-05-01")
                        .param("periodTo", "2026-04-01"))
                .andExpect(status().isBadRequest());

        // Trainer trainings (#13)
        String trainerAuth = basicAuth(activeFitness.username(), activeFitness.password());
        mockMvc.perform(get("/api/v1/trainers/" + activeFitness.username() + "/trainings")
                        .header(HttpHeaders.AUTHORIZATION, trainerAuth)
                        .param("traineeName", "Elena"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].trainingName").value("HIIT Blast"))
                .andExpect(jsonPath("$[0].traineeName").value("Elena Rios"));

        // Hard Delete Trainee (#7) cascades trainings and user while keeping trainer intact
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
