package antoniosanp.service;

import antoniosanp.domain.Trainer;
import antoniosanp.domain.TrainingType;
import antoniosanp.domain.User;
import antoniosanp.dto.request.ActivationStatusRequest;
import antoniosanp.dto.request.TrainerRegistrationRequest;
import antoniosanp.dto.request.UpdateTrainerRequest;
import antoniosanp.dto.response.RegistrationResponse;
import antoniosanp.dto.response.TrainerProfileResponse;
import antoniosanp.dto.response.UpdateTrainerResponse;
import antoniosanp.exception.EntityNotFoundException;
import antoniosanp.exception.InvalidStateException;
import antoniosanp.exception.ValidationException;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import antoniosanp.mapper.TrainerMapper;
import antoniosanp.monitoring.metrics.GymMetrics;
import antoniosanp.repository.TraineeRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import antoniosanp.repository.TrainerRepository;
import antoniosanp.repository.TrainingTypeRepository;
import antoniosanp.repository.UserRepository;
import antoniosanp.util.CredentialsGenerator;
import antoniosanp.validation.EntityValidator;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TrainerServiceTest {

    private static ValidatorFactory validatorFactory;

    @Mock
    private TrainerRepository trainerRepository;

    @Mock
    private TraineeRepository traineeRepository;

    @Mock
    private TrainingTypeRepository trainingTypeRepository;

    @Mock
    private UserRepository userRepository;

    private PasswordEncoder passwordEncoder;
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

        passwordEncoder = new BCryptPasswordEncoder(4);
        GymMetrics gymMetrics = new GymMetrics(new SimpleMeterRegistry(), traineeRepository, trainerRepository);

        trainerService = new TrainerService(
                trainerRepository,
                trainingTypeRepository,
                userRepository,
                new TrainerMapper(),
                new CredentialsGenerator(),
                passwordEncoder,
                entityValidator,
                gymMetrics
        );
    }

    @Test
    void register_shouldResolveSpecializationReturnRawPasswordAndPersistBcryptHash() {
        when(trainingTypeRepository.findByTrainingTypeNameIgnoreCase("FITNESS"))
                .thenReturn(Optional.of(new TrainingType(1L, "FITNESS")));
        when(userRepository.findUsernamesStartingWith("Michael.Brown")).thenReturn(List.of());
        when(trainerRepository.save(any(Trainer.class))).thenAnswer(inv -> {
            Trainer t = inv.getArgument(0);
            t.setId(5L);
            return t;
        });

        RegistrationResponse res = trainerService.register(
                new TrainerRegistrationRequest("Michael", "Brown", "FITNESS")
        );

        assertEquals("Michael.Brown", res.username());
        assertEquals(10, res.password().length());

        ArgumentCaptor<Trainer> captor = ArgumentCaptor.forClass(Trainer.class);
        verify(trainerRepository).save(captor.capture());
        String storedPassword = captor.getValue().getUser().getPassword();
        assertNotEquals(res.password(), storedPassword);
        assertEquals(60, storedPassword.length());
        assertTrue(storedPassword.startsWith("$2a$"));
        assertTrue(passwordEncoder.matches(res.password(), storedPassword));

        when(trainingTypeRepository.findByTrainingTypeNameIgnoreCase("UNKNOWN")).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () ->
                trainerService.register(new TrainerRegistrationRequest("Michael", "Brown", "UNKNOWN")));
    }

    @Test
    void getProfile_shouldReturnMappedProfile() {
        Trainer trainer = buildTrainer(1L, "Michael.Brown", true);
        when(trainerRepository.findByUsername("Michael.Brown")).thenReturn(Optional.of(trainer));

        TrainerProfileResponse profile = trainerService.getProfile("Michael.Brown");

        assertEquals("Michael", profile.firstName());
        assertEquals("FITNESS", profile.specialization());
        assertTrue(profile.isActive());
    }

    @Test
    void updateProfile_shouldKeepSpecializationReadOnly() {
        Trainer trainer = buildTrainer(1L, "Michael.Brown", true);
        when(trainerRepository.findByUsername("Michael.Brown")).thenReturn(Optional.of(trainer));
        when(trainerRepository.save(trainer)).thenReturn(trainer);

        UpdateTrainerResponse updated = trainerService.updateProfile(
                "Michael.Brown",
                new UpdateTrainerRequest("Michael.Brown", "Mike", "Brown", "FITNESS", true)
        );

        assertEquals("Mike", updated.firstName());
        assertEquals("FITNESS", updated.specialization());

        assertThrows(ValidationException.class, () -> trainerService.updateProfile(
                "Michael.Brown",
                new UpdateTrainerRequest("Michael.Brown", "Mike", "Brown", "YOGA", true)
        ));
    }

    @Test
    void updateActivationStatus_shouldBeNonIdempotent() {
        Trainer trainer = buildTrainer(1L, "Michael.Brown", true);
        when(trainerRepository.findByUsername("Michael.Brown")).thenReturn(Optional.of(trainer));
        when(trainerRepository.save(trainer)).thenReturn(trainer);

        assertThrows(InvalidStateException.class,
                () -> trainerService.updateActivationStatus("Michael.Brown", new ActivationStatusRequest(true)));

        trainerService.updateActivationStatus("Michael.Brown", new ActivationStatusRequest(false));
        assertFalse(trainer.getUser().getIsActive());
    }

    private Trainer buildTrainer(Long id, String username, boolean active) {
        User user = new User(id, "Michael", "Brown", username, "pass123456", active);
        return new Trainer(id, new TrainingType(1L, "FITNESS"), user);
    }
}
