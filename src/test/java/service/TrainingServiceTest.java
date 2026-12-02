package service;

import dao.TraineeDao;
import dao.TrainerDao;
import dao.TrainingDao;
import dao.TrainingTypeDao;
import domain.Trainee;
import domain.Trainer;
import domain.Training;
import domain.TrainingType;
import domain.User;
import exception.AuthenticationException;
import exception.EntityNotFoundException;
import exception.ValidationException;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import validation.EntityValidator;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TrainingServiceTest {

    private static ValidatorFactory validatorFactory;

    @Mock
    private TrainingDao trainingDao;

    @Mock
    private TraineeDao traineeDao;

    @Mock
    private TrainerDao trainerDao;

    @Mock
    private TrainingTypeDao trainingTypeDao;

    @Mock
    private AuthService authService;

    private TrainingService trainingService;

    @BeforeAll
    static void initValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
    }

    @AfterAll
    static void closeValidator() {
        if (validatorFactory != null) {
            validatorFactory.close();
        }
    }

    @BeforeEach
    void setUp() {
        EntityValidator entityValidator = new EntityValidator();
        entityValidator.setValidator(validatorFactory.getValidator());

        trainingService = new TrainingService();
        trainingService.setTrainingDao(trainingDao);
        trainingService.setTraineeDao(traineeDao);
        trainingService.setTrainerDao(trainerDao);
        trainingService.setTrainingTypeDao(trainingTypeDao);
        trainingService.setAuthService(authService);
        trainingService.setEntityValidator(entityValidator);
    }

    @Test
    void addTraining_shouldAuthenticateValidateSaveAndLinkTrainerToTrainee() {
        Trainee trainee = buildTrainee(1L, "John.Smith");
        Trainer trainer = buildTrainer(1L, "Michael.Brown");
        TrainingType fitness = new TrainingType(1L, "FITNESS");

        when(traineeDao.findByUsername("John.Smith")).thenReturn(Optional.of(trainee));
        when(trainerDao.findByUsername("Michael.Brown")).thenReturn(Optional.of(trainer));
        when(trainingTypeDao.findByName("FITNESS")).thenReturn(Optional.of(fitness));
        when(trainingDao.save(any(Training.class))).thenAnswer(inv -> {
            Training t = inv.getArgument(0);
            t.setId(100L);
            return t;
        });

        Training saved = trainingService.addTraining(
                "John.Smith", "pass123456",
                "John.Smith", "Michael.Brown",
                "Morning Cardio", "FITNESS",
                LocalDate.of(2026, 4, 1), 60
        );

        assertEquals(100L, saved.getId());
        assertEquals("Morning Cardio", saved.getTrainingName());
        assertEquals(60, saved.getTrainingDuration());
        assertTrue(trainee.getTrainers().contains(trainer));
        verify(authService).authenticateUser("John.Smith", "pass123456");
        verify(traineeDao).save(trainee);
    }

    @Test
    void addTraining_shouldFailWhenAuthenticationFails() {
        doThrow(new AuthenticationException("Invalid"))
                .when(authService).authenticateUser("John.Smith", "wrong");

        assertThrows(AuthenticationException.class, () ->
                trainingService.addTraining(
                        "John.Smith", "wrong",
                        "John.Smith", "Michael.Brown",
                        "Session", "FITNESS", LocalDate.now(), 45
                ));
        verify(trainingDao, never()).save(any());
    }

    @Test
    void addTraining_shouldThrowValidationExceptionWhenDurationIsNotPositive() {
        Trainee trainee = buildTrainee(1L, "John.Smith");
        Trainer trainer = buildTrainer(1L, "Michael.Brown");
        TrainingType fitness = new TrainingType(1L, "FITNESS");

        when(traineeDao.findByUsername("John.Smith")).thenReturn(Optional.of(trainee));
        when(trainerDao.findByUsername("Michael.Brown")).thenReturn(Optional.of(trainer));
        when(trainingTypeDao.findByName("FITNESS")).thenReturn(Optional.of(fitness));

        assertThrows(ValidationException.class, () ->
                trainingService.addTraining(
                        "John.Smith", "pass123456",
                        "John.Smith", "Michael.Brown",
                        "Bad Session", "FITNESS", LocalDate.now(), -10
                ));
        verify(trainingDao, never()).save(any());
    }

    @Test
    void addTraining_shouldThrowEntityNotFoundWhenTraineeDoesNotExist() {
        when(traineeDao.findByUsername("Missing.Trainee")).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () ->
                trainingService.addTraining(
                        "John.Smith", "pass123456",
                        "Missing.Trainee", "Michael.Brown",
                        "Session", "FITNESS", LocalDate.now(), 30
                ));
    }

    @Test
    void addTraining_shouldValidateBlankUsernamesAndMissingTrainerOrType() {
        assertThrows(ValidationException.class, () ->
                trainingService.addTraining("John.Smith", "pass123456", " ", "Michael.Brown",
                        "Session", "FITNESS", LocalDate.now(), 30));
        assertThrows(ValidationException.class, () ->
                trainingService.addTraining("John.Smith", "pass123456", "John.Smith", " ",
                        "Session", "FITNESS", LocalDate.now(), 30));
        assertThrows(ValidationException.class, () ->
                trainingService.addTraining("John.Smith", "pass123456", "John.Smith", "Michael.Brown",
                        "Session", " ", LocalDate.now(), 30));

        Trainee trainee = buildTrainee(1L, "John.Smith");
        when(traineeDao.findByUsername("John.Smith")).thenReturn(Optional.of(trainee));
        when(trainerDao.findByUsername("Missing.Trainer")).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () ->
                trainingService.addTraining("John.Smith", "pass123456", "John.Smith", "Missing.Trainer",
                        "Session", "FITNESS", LocalDate.now(), 30));

        Trainer trainer = buildTrainer(1L, "Michael.Brown");
        when(trainerDao.findByUsername("Michael.Brown")).thenReturn(Optional.of(trainer));
        when(trainingTypeDao.findByName("UNKNOWN")).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () ->
                trainingService.addTraining("John.Smith", "pass123456", "John.Smith", "Michael.Brown",
                        "Session", "UNKNOWN", LocalDate.now(), 30));
    }

    @Test
    void addTraining_shouldNotResaveTraineeWhenTrainerAlreadyAssigned() {
        Trainee trainee = buildTrainee(1L, "John.Smith");
        Trainer trainer = buildTrainer(1L, "Michael.Brown");
        trainee.getTrainers().add(trainer);
        TrainingType fitness = new TrainingType(1L, "FITNESS");

        when(traineeDao.findByUsername("John.Smith")).thenReturn(Optional.of(trainee));
        when(trainerDao.findByUsername("Michael.Brown")).thenReturn(Optional.of(trainer));
        when(trainingTypeDao.findByName("FITNESS")).thenReturn(Optional.of(fitness));
        when(trainingDao.save(any(Training.class))).thenAnswer(inv -> inv.getArgument(0));

        trainingService.addTraining("John.Smith", "pass123456", "John.Smith", "Michael.Brown",
                "Cardio", "FITNESS", LocalDate.of(2026, 4, 2), 40);

        verify(traineeDao, never()).save(any());
    }

    @Test
    void getTraineeTrainings_shouldAuthenticateTraineeAndDelegateToCriteriaQuery() {
        LocalDate from = LocalDate.of(2026, 1, 1);
        LocalDate to = LocalDate.of(2026, 12, 31);
        Training training = new Training(1L, buildTrainee(1L, "John.Smith"), buildTrainer(1L, "Michael.Brown"),
                "Yoga Flow", new TrainingType(2L, "YOGA"), LocalDate.of(2026, 5, 10), 45);

        when(trainingDao.findByTraineeUsernameAndCriteria("John.Smith", from, to, "Michael", "YOGA"))
                .thenReturn(List.of(training));

        List<Training> result = trainingService.getTraineeTrainings(
                "John.Smith", "pass123456", from, to, "Michael", "YOGA"
        );

        assertEquals(1, result.size());
        verify(authService).authenticateTrainee("John.Smith", "pass123456");
    }

    @Test
    void getTrainerTrainings_shouldAuthenticateTrainerAndDelegateToCriteriaQuery() {
        LocalDate from = LocalDate.of(2026, 1, 1);
        LocalDate to = LocalDate.of(2026, 12, 31);
        Training training = new Training(1L, buildTrainee(1L, "John.Smith"), buildTrainer(1L, "Michael.Brown"),
                "Strength", new TrainingType(1L, "FITNESS"), LocalDate.of(2026, 5, 10), 60);

        when(trainingDao.findByTrainerUsernameAndCriteria("Michael.Brown", from, to, "John"))
                .thenReturn(List.of(training));

        List<Training> result = trainingService.getTrainerTrainings(
                "Michael.Brown", "pass654321", from, to, "John"
        );

        assertEquals(1, result.size());
        verify(authService).authenticateTrainer("Michael.Brown", "pass654321");
    }

    private Trainee buildTrainee(Long id, String username) {
        User user = new User(id, "John", "Smith", username, "pass123456", true);
        return new Trainee(id, LocalDate.of(1998, 5, 15), "123 Main St", user);
    }

    private Trainer buildTrainer(Long id, String username) {
        User user = new User(id + 100, "Michael", "Brown", username, "pass654321", true);
        return new Trainer(id, new TrainingType(1L, "FITNESS"), user);
    }
}
