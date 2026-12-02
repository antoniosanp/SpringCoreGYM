package service;

import dao.TraineeDao;
import dao.TrainerDao;
import dao.UserDao;
import domain.Trainee;
import domain.Trainer;
import domain.TrainingType;
import domain.User;
import exception.AuthenticationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private TraineeDao traineeDao;

    @Mock
    private TrainerDao trainerDao;

    @Mock
    private UserDao userDao;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService();
        authService.setTraineeDao(traineeDao);
        authService.setTrainerDao(trainerDao);
        authService.setUserDao(userDao);
    }

    @Test
    void matchTraineeCredentials_shouldReturnTrueOnlyWhenUsernameAndPasswordMatch() {
        User user = new User(1L, "John", "Smith", "John.Smith", "secret1234", true);
        Trainee trainee = new Trainee(1L, null, null, user);
        when(traineeDao.findByUsername("John.Smith")).thenReturn(Optional.of(trainee));
        when(traineeDao.findByUsername("Unknown.User")).thenReturn(Optional.empty());

        assertTrue(authService.matchTraineeCredentials("John.Smith", "secret1234"));
        assertFalse(authService.matchTraineeCredentials("John.Smith", "wrong"));
        assertFalse(authService.matchTraineeCredentials("Unknown.User", "secret1234"));
        assertFalse(authService.matchTraineeCredentials(null, "secret1234"));
        assertFalse(authService.matchTraineeCredentials("John.Smith", " "));
    }

    @Test
    void matchTrainerCredentials_shouldReturnTrueOnlyWhenUsernameAndPasswordMatch() {
        User user = new User(2L, "Mike", "Brown", "Mike.Brown", "trainer123", true);
        Trainer trainer = new Trainer(1L, new TrainingType(1L, "FITNESS"), user);
        when(trainerDao.findByUsername("Mike.Brown")).thenReturn(Optional.of(trainer));

        assertTrue(authService.matchTrainerCredentials("Mike.Brown", "trainer123"));
        assertFalse(authService.matchTrainerCredentials("Mike.Brown", "wrong"));
        assertFalse(authService.matchTrainerCredentials("", "trainer123"));
    }

    @Test
    void authenticateTrainee_shouldPassOnValidAndThrowOnInvalid() {
        User user = new User(1L, "John", "Smith", "John.Smith", "secret1234", true);
        Trainee trainee = new Trainee(1L, null, null, user);
        when(traineeDao.findByUsername("John.Smith")).thenReturn(Optional.of(trainee));

        assertDoesNotThrow(() -> authService.authenticateTrainee("John.Smith", "secret1234"));
        assertThrows(AuthenticationException.class,
                () -> authService.authenticateTrainee("John.Smith", "badPassword"));
    }

    @Test
    void authenticateTrainer_shouldPassOnValidAndThrowOnInvalid() {
        User user = new User(2L, "Mike", "Brown", "Mike.Brown", "trainer123", true);
        Trainer trainer = new Trainer(1L, new TrainingType(1L, "YOGA"), user);
        when(trainerDao.findByUsername("Mike.Brown")).thenReturn(Optional.of(trainer));

        assertDoesNotThrow(() -> authService.authenticateTrainer("Mike.Brown", "trainer123"));
        assertThrows(AuthenticationException.class,
                () -> authService.authenticateTrainer("Mike.Brown", "badPassword"));
    }

    @Test
    void authenticateUser_shouldPassOnValidAndThrowOnInvalid() {
        User user = new User(1L, "John", "Smith", "John.Smith", "secret1234", true);
        when(userDao.findByUsername("John.Smith")).thenReturn(Optional.of(user));

        assertDoesNotThrow(() -> authService.authenticateUser("John.Smith", "secret1234"));
        assertThrows(AuthenticationException.class,
                () -> authService.authenticateUser("John.Smith", "wrong"));
        assertThrows(AuthenticationException.class,
                () -> authService.authenticateUser(null, "secret1234"));
    }
}
