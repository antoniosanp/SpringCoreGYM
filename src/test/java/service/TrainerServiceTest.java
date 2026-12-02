package service;

import dao.TrainerDao;
import dao.TrainingTypeDao;
import dao.UserDao;
import domain.Trainer;
import domain.TrainingType;
import domain.User;
import exception.AuthenticationException;
import exception.EntityNotFoundException;
import exception.InvalidStateException;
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
import util.CredentialsGenerator;
import validation.EntityValidator;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TrainerServiceTest {

    private static ValidatorFactory validatorFactory;

    @Mock
    private TrainerDao trainerDao;

    @Mock
    private TrainingTypeDao trainingTypeDao;

    @Mock
    private UserDao userDao;

    @Mock
    private AuthService authService;

    private TrainerService trainerService;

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

        trainerService = new TrainerService();
        trainerService.setTrainerDao(trainerDao);
        trainerService.setTrainingTypeDao(trainingTypeDao);
        trainerService.setUserDao(userDao);
        trainerService.setAuthService(authService);
        trainerService.setCredentialsGenerator(new CredentialsGenerator());
        trainerService.setEntityValidator(entityValidator);
    }

    @Test
    void create_shouldResolveSpecializationGenerateCredentialsAndSave() {
        TrainingType fitness = new TrainingType(1L, "FITNESS");
        when(trainingTypeDao.findByName("FITNESS")).thenReturn(Optional.of(fitness));
        when(userDao.findUsernamesStartingWith("Michael.Brown")).thenReturn(List.of("Michael.Brown"));
        when(trainerDao.save(any(Trainer.class))).thenAnswer(inv -> {
            Trainer t = inv.getArgument(0);
            t.setId(5L);
            return t;
        });

        User user = new User(null, "Michael", "Brown", null, null, null);
        Trainer input = new Trainer(null, null, user);

        Trainer created = trainerService.create(input, "FITNESS");

        assertEquals(5L, created.getId());
        assertEquals("Michael.Brown1", created.getUser().getUsername());
        assertEquals(10, created.getUser().getPassword().length());
        assertEquals("FITNESS", created.getSpecialization().getTrainingTypeName());
        assertTrue(created.getUser().getIsActive());
        verify(trainerDao).save(input);
    }

    @Test
    void create_shouldThrowWhenSpecializationMissingOrUnknown() {
        User user = new User(null, "Michael", "Brown", null, null, true);
        Trainer input = new Trainer(null, null, user);

        assertThrows(ValidationException.class, () -> trainerService.create(input, " "));

        when(trainingTypeDao.findByName("UNKNOWN")).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> trainerService.create(input, "UNKNOWN"));
    }

    @Test
    void matchCredentialsAndSelectByUsername_shouldAuthenticateAndReturnTrainer() {
        Trainer existing = buildTrainer(1L, "Michael.Brown", "pass123456", true);
        when(authService.matchTrainerCredentials("Michael.Brown", "pass123456")).thenReturn(true);
        when(trainerDao.findByUsername("Michael.Brown")).thenReturn(Optional.of(existing));

        assertTrue(trainerService.matchCredentials("Michael.Brown", "pass123456"));
        Trainer found = trainerService.selectByUsername("Michael.Brown", "pass123456");
        assertEquals("Michael.Brown", found.getUser().getUsername());
        verify(authService).authenticateTrainer("Michael.Brown", "pass123456");
    }

    @Test
    void changePassword_shouldAuthenticateAndUpdatePassword() {
        Trainer existing = buildTrainer(1L, "Michael.Brown", "oldPass123", true);
        when(trainerDao.findByUsername("Michael.Brown")).thenReturn(Optional.of(existing));

        trainerService.changePassword("Michael.Brown", "oldPass123", "newPass456");

        assertEquals("newPass456", existing.getUser().getPassword());
        verify(trainerDao).save(existing);

        doThrow(new AuthenticationException("Invalid"))
                .when(authService).authenticateTrainer("Michael.Brown", "wrong");
        assertThrows(AuthenticationException.class,
                () -> trainerService.changePassword("Michael.Brown", "wrong", "newPass"));
    }

    @Test
    void update_shouldUpdateProfileAndSpecialization() {
        Trainer existing = buildTrainer(1L, "Michael.Brown", "pass123456", true);
        TrainingType yoga = new TrainingType(2L, "YOGA");
        when(trainerDao.findByUsername("Michael.Brown")).thenReturn(Optional.of(existing));
        when(trainingTypeDao.findByName("YOGA")).thenReturn(Optional.of(yoga));
        when(trainerDao.save(existing)).thenReturn(existing);

        User updatedUser = new User(null, "Mike", "Browning", null, null, true);
        Trainer updatedData = new Trainer(null, null, updatedUser);

        Trainer saved = trainerService.update("Michael.Brown", "pass123456", updatedData, "YOGA");

        assertEquals("Mike", saved.getUser().getFirstName());
        assertEquals("YOGA", saved.getSpecialization().getTrainingTypeName());
        verify(trainerDao).save(existing);
    }

    @Test
    void activateAndDeactivate_shouldBeNonIdempotent() {
        Trainer activeTrainer = buildTrainer(1L, "Michael.Brown", "pass123456", true);
        when(trainerDao.findByUsername("Michael.Brown")).thenReturn(Optional.of(activeTrainer));
        when(trainerDao.save(activeTrainer)).thenReturn(activeTrainer);

        assertThrows(InvalidStateException.class,
                () -> trainerService.activate("Michael.Brown", "pass123456"));

        trainerService.deactivate("Michael.Brown", "pass123456");
        assertFalse(activeTrainer.getUser().getIsActive());

        assertThrows(InvalidStateException.class,
                () -> trainerService.deactivate("Michael.Brown", "pass123456"));

        trainerService.activate("Michael.Brown", "pass123456");
        assertTrue(activeTrainer.getUser().getIsActive());
    }

    @Test
    void getUnassignedTrainers_shouldAuthenticateTraineeAndReturnResults() {
        Trainer unassigned = buildTrainer(2L, "Sara.Lee", "pass999999", true);
        when(trainerDao.findUnassignedByTraineeUsername("John.Smith")).thenReturn(List.of(unassigned));

        List<Trainer> result = trainerService.getUnassignedTrainers("John.Smith", "pass123456");

        assertEquals(1, result.size());
        assertEquals("Sara.Lee", result.get(0).getUser().getUsername());
        verify(authService).authenticateTrainee("John.Smith", "pass123456");
    }

    @Test
    void createAndUpdateAndChangePassword_shouldValidateEdgeCases() {
        assertThrows(ValidationException.class, () -> trainerService.create(null, "FITNESS"));
        assertThrows(ValidationException.class, () ->
                trainerService.create(new Trainer(null, null, new User(null, "", "Brown", null, null, true)), "FITNESS"));

        assertThrows(ValidationException.class,
                () -> trainerService.changePassword("Michael.Brown", "pass123456", " "));
        assertThrows(ValidationException.class,
                () -> trainerService.update("Michael.Brown", "pass123456", null, null));

        Trainer existing = buildTrainer(1L, "Michael.Brown", "pass123456", true);
        when(trainerDao.findByUsername("Michael.Brown")).thenReturn(Optional.of(existing));
        when(trainerDao.save(existing)).thenReturn(existing);

        // Update keeping existing specialization when specializationName is null
        Trainer updated = trainerService.update(
                "Michael.Brown", "pass123456",
                new Trainer(null, null, new User(null, "Mike", "Brown", null, null, true)),
                null
        );
        assertEquals("FITNESS", updated.getSpecialization().getTrainingTypeName());

        // Blank specialization on update throws ValidationException
        assertThrows(ValidationException.class, () -> trainerService.update(
                "Michael.Brown", "pass123456",
                new Trainer(null, null, new User(null, "Mike", "Brown", null, null, true)),
                " "
        ));

        // Unknown specialization on update throws EntityNotFoundException
        when(trainingTypeDao.findByName("INVALID")).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> trainerService.update(
                "Michael.Brown", "pass123456",
                new Trainer(null, null, new User(null, "Mike", "Brown", null, null, true)),
                "INVALID"
        ));
    }

    private Trainer buildTrainer(Long id, String username, String password, boolean active) {
        User user = new User(id, "Michael", "Brown", username, password, active);
        return new Trainer(id, new TrainingType(1L, "FITNESS"), user);
    }
}
