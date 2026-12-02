package integration;

import config.AppConfig;
import dao.TrainingTypeDao;
import dao.UserDao;
import domain.Trainee;
import domain.Trainer;
import domain.Training;
import domain.TrainingType;
import domain.User;
import exception.AuthenticationException;
import exception.InvalidStateException;
import exception.ValidationException;
import facade.GymFacade;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.testcontainers.containers.PostgreSQLContainer;

import javax.sql.DataSource;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringJUnitConfig(AppConfig.class)
class GymIntegrationTest {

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
    private GymFacade gymFacade;

    @Autowired
    private TrainingTypeDao trainingTypeDao;

    @Autowired
    private UserDao userDao;

    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void cleanMutableTables() {
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.execute("TRUNCATE TABLE trainings, trainee_trainer, trainees, trainers, users RESTART IDENTITY CASCADE");
    }

    @Test
    void contextStartup_shouldValidateSchemaAndExposeConstantTrainingTypes() {
        List<TrainingType> types = trainingTypeDao.findAll();

        assertEquals(5, types.size());
        assertTrue(types.stream().anyMatch(t -> "FITNESS".equals(t.getTrainingTypeName())));
        assertTrue(types.stream().anyMatch(t -> "YOGA".equals(t.getTrainingTypeName())));
        assertTrue(types.stream().anyMatch(t -> "ZUMBA".equals(t.getTrainingTypeName())));
        assertTrue(types.stream().anyMatch(t -> "STRETCHING".equals(t.getTrainingTypeName())));
        assertTrue(types.stream().anyMatch(t -> "RESISTANCE".equals(t.getTrainingTypeName())));
    }

    @Test
    void createAndAuthenticate_shouldPersistSeparatePKsHandleUsernameCollisionsAndCheckCredentials() {
        Trainer trainer = gymFacade.createTrainer(
                new Trainer(null, null, new User(null, "Michael", "Brown", null, null, null)),
                "FITNESS"
        );
        Trainee firstTrainee = gymFacade.createTrainee(
                new Trainee(null, LocalDate.of(1998, 5, 15), "123 Main St",
                        new User(null, "John", "Smith", null, null, null))
        );
        Trainee secondTrainee = gymFacade.createTrainee(
                new Trainee(null, LocalDate.of(2000, 8, 20), "456 Oak St",
                        new User(null, "John", "Smith", null, null, null))
        );

        assertNotNull(trainer.getId());
        assertNotNull(trainer.getUser().getId());
        assertEquals("Michael.Brown", trainer.getUser().getUsername());
        assertEquals(10, trainer.getUser().getPassword().length());

        assertEquals("John.Smith", firstTrainee.getUser().getUsername());
        assertEquals("John.Smith1", secondTrainee.getUser().getUsername());

        assertTrue(gymFacade.matchTrainerCredentials("Michael.Brown", trainer.getUser().getPassword()));
        assertFalse(gymFacade.matchTrainerCredentials("Michael.Brown", "wrongPass0"));
        assertTrue(gymFacade.matchTraineeCredentials("John.Smith", firstTrainee.getUser().getPassword()));
        assertFalse(gymFacade.matchTraineeCredentials("John.Smith", "wrongPass0"));

        Trainee loaded = gymFacade.selectTraineeByUsername("John.Smith", firstTrainee.getUser().getPassword());
        assertEquals("123 Main St", loaded.getAddress());

        assertThrows(AuthenticationException.class,
                () -> gymFacade.selectTraineeByUsername("John.Smith", "invalidPass"));
        assertThrows(AuthenticationException.class,
                () -> gymFacade.selectTrainerByUsername("Michael.Brown", "invalidPass"));
    }

    @Test
    void passwordChangeUpdateAndNonIdempotentActivation_shouldPersistInPostgres() {
        Trainee trainee = gymFacade.createTrainee(
                new Trainee(null, LocalDate.of(1995, 2, 10), "Old Address",
                        new User(null, "Alice", "Green", null, null, null))
        );
        String oldPass = trainee.getUser().getPassword();
        String newPass = "NewPass123";

        gymFacade.changeTraineePassword("Alice.Green", oldPass, newPass);
        assertFalse(gymFacade.matchTraineeCredentials("Alice.Green", oldPass));
        assertTrue(gymFacade.matchTraineeCredentials("Alice.Green", newPass));

        Trainee updatePayload = new Trainee(null, LocalDate.of(1995, 2, 10), "New Address",
                new User(null, "Alicia", "Greenwood", null, null, true));
        gymFacade.updateTrainee("Alice.Green", newPass, updatePayload);

        Trainee reloaded = gymFacade.selectTraineeByUsername("Alice.Green", newPass);
        assertEquals("Alicia", reloaded.getUser().getFirstName());
        assertEquals("New Address", reloaded.getAddress());

        Trainee invalidUpdate = new Trainee(null, null, null,
                new User(null, " ", "Greenwood", null, null, true));
        assertThrows(ValidationException.class,
                () -> gymFacade.updateTrainee("Alice.Green", newPass, invalidUpdate));

        // Non-idempotent activate/deactivate
        assertThrows(InvalidStateException.class, () -> gymFacade.activateTrainee("Alice.Green", newPass));
        gymFacade.deactivateTrainee("Alice.Green", newPass);
        assertFalse(gymFacade.selectTraineeByUsername("Alice.Green", newPass).getUser().getIsActive());
        assertThrows(InvalidStateException.class, () -> gymFacade.deactivateTrainee("Alice.Green", newPass));
        gymFacade.activateTrainee("Alice.Green", newPass);
        assertTrue(gymFacade.selectTraineeByUsername("Alice.Green", newPass).getUser().getIsActive());

        // Same for Trainer
        Trainer trainer = gymFacade.createTrainer(
                new Trainer(null, null, new User(null, "Carlos", "Diaz", null, null, null)),
                "FITNESS"
        );
        String trainerPass = trainer.getUser().getPassword();
        gymFacade.updateTrainer("Carlos.Diaz", trainerPass,
                new Trainer(null, null, new User(null, "Carl", "Diaz", null, null, true)), "YOGA");
        Trainer updatedTrainer = gymFacade.selectTrainerByUsername("Carlos.Diaz", trainerPass);
        assertEquals("YOGA", updatedTrainer.getSpecialization().getTrainingTypeName());

        assertThrows(InvalidStateException.class, () -> gymFacade.activateTrainer("Carlos.Diaz", trainerPass));
        gymFacade.deactivateTrainer("Carlos.Diaz", trainerPass);
        assertThrows(InvalidStateException.class, () -> gymFacade.deactivateTrainer("Carlos.Diaz", trainerPass));
    }

    @Test
    void manyToManyTrainersListAndUnassignedActiveTrainers_shouldWorkCorrectly() {
        Trainee trainee = gymFacade.createTrainee(
                new Trainee(null, LocalDate.of(1999, 1, 1), "Main St",
                        new User(null, "Elena", "Rios", null, null, null))
        );
        Trainer activeAssigned = gymFacade.createTrainer(
                new Trainer(null, null, new User(null, "Active", "One", null, null, null)), "FITNESS");
        Trainer activeUnassigned = gymFacade.createTrainer(
                new Trainer(null, null, new User(null, "Active", "Two", null, null, null)), "YOGA");
        Trainer inactiveTrainer = gymFacade.createTrainer(
                new Trainer(null, null, new User(null, "Inactive", "Three", null, null, null)), "ZUMBA");

        gymFacade.deactivateTrainer(inactiveTrainer.getUser().getUsername(), inactiveTrainer.getUser().getPassword());

        String traineeUser = trainee.getUser().getUsername();
        String traineePass = trainee.getUser().getPassword();

        gymFacade.updateTraineeTrainersList(traineeUser, traineePass,
                List.of(activeAssigned.getUser().getUsername()));

        List<Trainer> unassigned = gymFacade.getUnassignedTrainers(traineeUser, traineePass);
        assertEquals(1, unassigned.size());
        assertEquals(activeUnassigned.getUser().getUsername(), unassigned.get(0).getUser().getUsername());

        gymFacade.updateTraineeTrainersList(traineeUser, traineePass,
                List.of(activeAssigned.getUser().getUsername(), activeUnassigned.getUser().getUsername()));

        assertTrue(gymFacade.getUnassignedTrainers(traineeUser, traineePass).isEmpty());
        assertEquals(2, gymFacade.selectTraineeByUsername(traineeUser, traineePass).getTrainers().size());
    }

    @Test
    void criteriaApiQueries_shouldFilterTrainingsWithOptionalAndNullParameters() {
        Trainee trainee = gymFacade.createTrainee(
                new Trainee(null, LocalDate.of(1997, 6, 12), "742 Evergreen",
                        new User(null, "Jane", "Doe", null, null, null))
        );
        Trainer fitnessTrainer = gymFacade.createTrainer(
                new Trainer(null, null, new User(null, "Mike", "Ross", null, null, null)), "FITNESS");
        Trainer yogaTrainer = gymFacade.createTrainer(
                new Trainer(null, null, new User(null, "Sara", "Lee", null, null, null)), "YOGA");

        String traineeUser = trainee.getUser().getUsername();
        String traineePass = trainee.getUser().getPassword();

        gymFacade.addTraining(traineeUser, traineePass, traineeUser, fitnessTrainer.getUser().getUsername(),
                "HIIT Blast", "FITNESS", LocalDate.of(2026, 3, 1), 45);
        gymFacade.addTraining(traineeUser, traineePass, traineeUser, yogaTrainer.getUser().getUsername(),
                "Morning Yoga", "YOGA", LocalDate.of(2026, 4, 15), 60);
        gymFacade.addTraining(traineeUser, traineePass, traineeUser, fitnessTrainer.getUser().getUsername(),
                "Strength Core", "FITNESS", LocalDate.of(2026, 5, 20), 50);

        // All optional filters null
        List<Training> allTraineeTrainings = gymFacade.getTraineeTrainings(
                traineeUser, traineePass, null, null, null, null);
        assertEquals(3, allTraineeTrainings.size());

        // Combined Criteria filters for Trainee
        List<Training> filteredForTrainee = gymFacade.getTraineeTrainings(
                traineeUser, traineePass,
                LocalDate.of(2026, 4, 1), LocalDate.of(2026, 5, 31),
                "Mike Ross", "FITNESS");
        assertEquals(1, filteredForTrainee.size());
        assertEquals("Strength Core", filteredForTrainee.get(0).getTrainingName());
        assertEquals("FITNESS", filteredForTrainee.get(0).getTrainingType().getTrainingTypeName());

        // Trainer trainings query
        List<Training> fitnessTrainerTrainings = gymFacade.getTrainerTrainings(
                fitnessTrainer.getUser().getUsername(),
                fitnessTrainer.getUser().getPassword(),
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 4, 1),
                "Jane");
        assertEquals(1, fitnessTrainerTrainings.size());
        assertEquals("HIIT Blast", fitnessTrainerTrainings.get(0).getTrainingName());
        assertEquals("Jane.Doe", fitnessTrainerTrainings.get(0).getTrainee().getUser().getUsername());
    }

    @Test
    void deleteTrainee_shouldHardDeleteTraineeUserAndCascadeTrainingsWhileKeepingTrainerIntact() {
        Trainee trainee = gymFacade.createTrainee(
                new Trainee(null, LocalDate.of(2001, 7, 7), "Ocean Dr",
                        new User(null, "Lucas", "Silva", null, null, null))
        );
        Trainer trainer = gymFacade.createTrainer(
                new Trainer(null, null, new User(null, "Coach", "Carter", null, null, null)), "RESISTANCE");

        String traineeUser = trainee.getUser().getUsername();
        String traineePass = trainee.getUser().getPassword();
        String trainerUser = trainer.getUser().getUsername();
        String trainerPass = trainer.getUser().getPassword();

        gymFacade.addTraining(traineeUser, traineePass, traineeUser, trainerUser,
                "Leg Day", "RESISTANCE", LocalDate.of(2026, 6, 1), 60);
        gymFacade.addTraining(traineeUser, traineePass, traineeUser, trainerUser,
                "Upper Body", "RESISTANCE", LocalDate.of(2026, 6, 5), 55);

        assertEquals(2, gymFacade.getTrainerTrainings(trainerUser, trainerPass, null, null, null).size());

        // Hard delete trainee
        gymFacade.deleteTraineeByUsername(traineeUser, traineePass);

        assertFalse(gymFacade.matchTraineeCredentials(traineeUser, traineePass));
        assertTrue(userDao.findByUsername(traineeUser).isEmpty());
        // Relevant trainings cascade-deleted
        assertTrue(gymFacade.getTrainerTrainings(trainerUser, trainerPass, null, null, null).isEmpty());
        // Trainer remains intact
        Trainer remainingTrainer = gymFacade.selectTrainerByUsername(trainerUser, trainerPass);
        assertEquals(trainerUser, remainingTrainer.getUser().getUsername());
    }
}
