package antoniosanp.service;

import antoniosanp.domain.User;
import antoniosanp.dto.request.ChangeLoginRequest;
import antoniosanp.exception.AccessDeniedException;
import antoniosanp.exception.AuthenticationException;
import antoniosanp.exception.ValidationException;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import antoniosanp.monitoring.metrics.GymMetrics;
import antoniosanp.repository.TraineeRepository;
import antoniosanp.repository.TrainerRepository;
import antoniosanp.repository.UserRepository;
import antoniosanp.validation.EntityValidator;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static ValidatorFactory validatorFactory;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TraineeRepository traineeRepository;

    @Mock
    private TrainerRepository trainerRepository;

    private SimpleMeterRegistry meterRegistry;
    private AuthService authService;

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
        meterRegistry = new SimpleMeterRegistry();
        GymMetrics gymMetrics = new GymMetrics(meterRegistry, traineeRepository, trainerRepository);
        authService = new AuthService(userRepository, entityValidator, gymMetrics);
    }

    @Test
    void authenticateUser_shouldSucceedForValidCredentialsAndFailOtherwise() {
        User user = new User(1L, "John", "Smith", "John.Smith", "Secret1234", true);
        when(userRepository.findByUsername("John.Smith")).thenReturn(Optional.of(user));

        assertDoesNotThrow(() -> authService.authenticateUser("John.Smith", "Secret1234"));
        assertThrows(AuthenticationException.class, () -> authService.authenticateUser("John.Smith", "WrongPass"));
        assertThrows(AuthenticationException.class, () -> authService.authenticateUser(" ", "Secret1234"));
        assertThrows(AuthenticationException.class, () -> authService.authenticateUser("John.Smith", null));

        assertEquals(1.0, meterRegistry.get(GymMetrics.METRIC_LOGIN_ATTEMPTS).tag("outcome", "success").counter().count());
        assertEquals(3.0, meterRegistry.get(GymMetrics.METRIC_LOGIN_ATTEMPTS).tag("outcome", "failure").counter().count());
    }

    @Test
    void changePassword_shouldUpdatePasswordAndRejectSamePassword() {
        User user = new User(1L, "John", "Smith", "John.Smith", "OldPass123", true);
        when(userRepository.findByUsername("John.Smith")).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);

        authService.changePassword(new ChangeLoginRequest("John.Smith", "OldPass123", "NewPass456"));

        assertEquals("NewPass456", user.getPassword());
        verify(userRepository).save(user);

        assertThrows(ValidationException.class, () ->
                authService.changePassword(new ChangeLoginRequest("John.Smith", "NewPass456", "NewPass456")));
        assertThrows(AuthenticationException.class, () ->
                authService.changePassword(new ChangeLoginRequest("John.Smith", "WrongOld", "Another999")));
    }

    @Test
    void verifyOwner_shouldAllowMatchingUserAndDenyDifferentUser() {
        assertDoesNotThrow(() -> authService.verifyOwner("John.Smith", "John.Smith"));
        assertThrows(AccessDeniedException.class, () -> authService.verifyOwner("Jane.Doe", "John.Smith"));
        assertThrows(AccessDeniedException.class, () -> authService.verifyOwner(null, "John.Smith"));
    }
}
