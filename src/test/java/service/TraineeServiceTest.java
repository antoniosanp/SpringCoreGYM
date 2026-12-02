package service;

import dao.TraineeDao;
import dao.TrainerDao;
import dao.UserDao;
import domain.Trainee;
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

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TraineeServiceTest {

    private static ValidatorFactory validatorFactory;

    @Mock
    private TraineeDao traineeDao;

    @Mock
    private TrainerDao trainerDao;

    @Mock
    private UserDao userDao;

    @Mock
    private AuthService authService;

    private TraineeService traineeService;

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

        traineeService = new TraineeService();
        traineeService.setTraineeDao(traineeDao);
        traineeService.setTrainerDao(trainerDao);
        traineeService.setUserDao(userDao);
        traineeService.setAuthService(authService);
        traineeService.setCredentialsGenerator(new CredentialsGenerator());
        traineeService.setEntityValidator(entityValidator);
    }

    @Test
    void create_shouldGenerateUsernameWithSerialOnCollisionAndTenCharPassword() {
        when(userDao.findUsernamesStartingWith("John.Smith"))
                .thenReturn(List.of("John.Smith", "John.Smith1"));
        when(traineeDao.save(any(Trainee.class))).thenAnswer(inv -> {
            Trainee t = inv.getArgument(0);
            t.setId(10L);
            return t;
        });

        User user = new User(null, "John", "Smith", null, null, null);
        Trainee input = new Trainee(null, LocalDate.of(2000, 3, 10), "123 Main St", user);

        Trainee created = traineeService.create(input);

        assertEquals(10L, created.getId());
        assertEquals("John.Smith2", created.getUser().getUsername());
        assertNotNull(created.getUser().getPassword());
        assertEquals(10, created.getUser().getPassword().length());
        assertTrue(created.getUser().getIsActive());
        verify(traineeDao).save(input);
    }

    @Test
    void create_shouldThrowValidationExceptionWhenRequiredFieldsMissing() {
        assertThrows(ValidationException.class, () -> traineeService.create(null));

        User blankUser = new User(null, " ", "Smith", null, null, true);
        Trainee invalid = new Trainee(null, null, null, blankUser);
        assertThrows(ValidationException.class, () -> traineeService.create(invalid));
        verify(traineeDao, never()).save(any());
    }

    @Test
    void matchCredentials_shouldDelegateToAuthService() {
        when(authService.matchTraineeCredentials("John.Smith", "pass123456")).thenReturn(true);
        assertTrue(traineeService.matchCredentials("John.Smith", "pass123456"));
    }

    @Test
    void selectByUsername_shouldAuthenticateAndReturnTrainee() {
        Trainee existing = buildTrainee(1L, "John.Smith", "pass123456", true);
        when(traineeDao.findByUsername("John.Smith")).thenReturn(Optional.of(existing));

        Trainee found = traineeService.selectByUsername("John.Smith", "pass123456");

        assertEquals("John.Smith", found.getUser().getUsername());
        verify(authService).authenticateTrainee("John.Smith", "pass123456");
    }

    @Test
    void selectByUsername_shouldFailWhenAuthenticationFails() {
        doThrow(new AuthenticationException("Invalid"))
                .when(authService).authenticateTrainee("John.Smith", "wrong");

        assertThrows(AuthenticationException.class,
                () -> traineeService.selectByUsername("John.Smith", "wrong"));
        verify(traineeDao, never()).findByUsername(any());
    }

    @Test
    void changePassword_shouldUpdatePasswordAndRejectBlankPassword() {
        Trainee existing = buildTrainee(1L, "John.Smith", "oldPass123", true);
        when(traineeDao.findByUsername("John.Smith")).thenReturn(Optional.of(existing));

        traineeService.changePassword("John.Smith", "oldPass123", "newPass456");

        assertEquals("newPass456", existing.getUser().getPassword());
        verify(traineeDao).save(existing);

        assertThrows(ValidationException.class,
                () -> traineeService.changePassword("John.Smith", "newPass456", " "));
    }

    @Test
    void update_shouldUpdateProfileAndValidateRequiredFields() {
        Trainee existing = buildTrainee(1L, "John.Smith", "pass123456", true);
        when(traineeDao.findByUsername("John.Smith")).thenReturn(Optional.of(existing));
        when(traineeDao.save(existing)).thenReturn(existing);

        User updatedUser = new User(null, "Johnny", "Smithson", null, null, false);
        Trainee updatedData = new Trainee(null, LocalDate.of(1999, 1, 1), "456 Oak Ave", updatedUser);

        Trainee result = traineeService.update("John.Smith", "pass123456", updatedData);

        assertEquals("Johnny", result.getUser().getFirstName());
        assertEquals("456 Oak Ave", result.getAddress());
        assertFalse(result.getUser().getIsActive());
        verify(traineeDao).save(existing);

        User invalidUser = new User(null, "", "Smith", null, null, true);
        Trainee invalidData = new Trainee(null, null, null, invalidUser);
        assertThrows(ValidationException.class,
                () -> traineeService.update("John.Smith", "pass123456", invalidData));
    }

    @Test
    void activateAndDeactivate_shouldBeNonIdempotent() {
        Trainee activeTrainee = buildTrainee(1L, "John.Smith", "pass123456", true);
        when(traineeDao.findByUsername("John.Smith")).thenReturn(Optional.of(activeTrainee));
        when(traineeDao.save(activeTrainee)).thenReturn(activeTrainee);

        assertThrows(InvalidStateException.class,
                () -> traineeService.activate("John.Smith", "pass123456"));

        traineeService.deactivate("John.Smith", "pass123456");
        assertFalse(activeTrainee.getUser().getIsActive());

        assertThrows(InvalidStateException.class,
                () -> traineeService.deactivate("John.Smith", "pass123456"));

        traineeService.activate("John.Smith", "pass123456");
        assertTrue(activeTrainee.getUser().getIsActive());
    }

    @Test
    void deleteByUsername_shouldClearTrainersAndDeleteTrainee() {
        Trainee existing = buildTrainee(1L, "John.Smith", "pass123456", true);
        Trainer trainer = buildTrainer(1L, "Mike.Brown");
        existing.getTrainers().add(trainer);
        when(traineeDao.findByUsername("John.Smith")).thenReturn(Optional.of(existing));

        traineeService.deleteByUsername("John.Smith", "pass123456");

        assertTrue(existing.getTrainers().isEmpty());
        verify(traineeDao).delete(existing);
    }

    @Test
    void updateTrainersList_shouldReplaceTrainersAndThrowWhenAnyMissing() {
        Trainee existing = buildTrainee(1L, "John.Smith", "pass123456", true);
        Trainer t1 = buildTrainer(1L, "Mike.Brown");
        Trainer t2 = buildTrainer(2L, "Sara.Lee");
        when(traineeDao.findByUsername("John.Smith")).thenReturn(Optional.of(existing));
        when(trainerDao.findByUsernames(Set.of("Mike.Brown", "Sara.Lee"))).thenReturn(List.of(t1, t2));
        when(traineeDao.save(existing)).thenReturn(existing);

        Trainee updated = traineeService.updateTrainersList(
                "John.Smith", "pass123456", List.of("Mike.Brown", "Sara.Lee")
        );

        assertEquals(2, updated.getTrainers().size());
        verify(traineeDao).save(existing);

        when(trainerDao.findByUsernames(Set.of("Mike.Brown", "Missing.Trainer"))).thenReturn(List.of(t1));
        assertThrows(EntityNotFoundException.class, () ->
                traineeService.updateTrainersList("John.Smith", "pass123456", List.of("Mike.Brown", "Missing.Trainer")));

        assertThrows(ValidationException.class, () ->
                traineeService.updateTrainersList("John.Smith", "pass123456", null));
    }

    @Test
    void updateTrainersList_shouldClearAllTrainersWhenListIsEmpty() {
        Trainee existing = buildTrainee(1L, "John.Smith", "pass123456", true);
        existing.getTrainers().add(buildTrainer(1L, "Mike.Brown"));
        when(traineeDao.findByUsername("John.Smith")).thenReturn(Optional.of(existing));
        when(trainerDao.findByUsernames(Set.of())).thenReturn(List.of());
        when(traineeDao.save(existing)).thenReturn(existing);

        Trainee updated = traineeService.updateTrainersList("John.Smith", "pass123456", List.of());

        assertTrue(updated.getTrainers().isEmpty());
        verify(traineeDao).save(existing);
    }

    @Test
    void updateAndSelectAndDelete_shouldHandleNullPayloadsAndMissingTrainee() {
        assertThrows(ValidationException.class,
                () -> traineeService.update("John.Smith", "pass123456", null));
        assertThrows(ValidationException.class,
                () -> traineeService.update("John.Smith", "pass123456", new Trainee(null, null, null, null)));

        when(traineeDao.findByUsername("Missing.User")).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class,
                () -> traineeService.selectByUsername("Missing.User", "pass123456"));
        assertThrows(EntityNotFoundException.class,
                () -> traineeService.deleteByUsername("Missing.User", "pass123456"));
    }

    private Trainee buildTrainee(Long id, String username, String password, boolean active) {
        User user = new User(id, "John", "Smith", username, password, active);
        return new Trainee(id, LocalDate.of(1998, 5, 15), "123 Main St", user);
    }

    private Trainer buildTrainer(Long id, String username) {
        User user = new User(id + 100, "Trainer", "One", username, "pass123456", true);
        return new Trainer(id, new TrainingType(1L, "FITNESS"), user);
    }
}
