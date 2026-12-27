package antoniosanp.service;

import antoniosanp.client.dto.WorkloadActionType;
import antoniosanp.domain.Trainee;
import antoniosanp.domain.Trainer;
import antoniosanp.domain.Training;
import antoniosanp.domain.TrainingType;
import antoniosanp.domain.User;
import antoniosanp.dto.request.ActivationStatusRequest;
import antoniosanp.dto.request.TraineeRegistrationRequest;
import antoniosanp.dto.request.UpdateTraineeRequest;
import antoniosanp.dto.request.UpdateTraineeTrainersRequest;
import antoniosanp.dto.response.RegistrationResponse;
import antoniosanp.dto.response.TraineeProfileResponse;
import antoniosanp.dto.response.TrainerSummaryResponse;
import antoniosanp.dto.response.UpdateTraineeResponse;
import antoniosanp.event.WorkloadEvent;
import antoniosanp.exception.EntityNotFoundException;
import antoniosanp.exception.InvalidStateException;
import antoniosanp.exception.ValidationException;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import antoniosanp.mapper.TraineeMapper;
import antoniosanp.mapper.TrainerMapper;
import antoniosanp.monitoring.metrics.GymMetrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import antoniosanp.repository.TraineeRepository;
import antoniosanp.repository.TrainerRepository;
import antoniosanp.repository.UserRepository;
import antoniosanp.util.CredentialsGenerator;
import antoniosanp.validation.EntityValidator;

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
    private TraineeRepository traineeRepository;

    @Mock
    private TrainerRepository trainerRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private PasswordEncoder passwordEncoder;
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

        passwordEncoder = new BCryptPasswordEncoder(4);
        GymMetrics gymMetrics = new GymMetrics(new SimpleMeterRegistry(), traineeRepository, trainerRepository);

        traineeService = new TraineeService(
                traineeRepository,
                trainerRepository,
                userRepository,
                new TraineeMapper(),
                new TrainerMapper(),
                new CredentialsGenerator(),
                passwordEncoder,
                entityValidator,
                gymMetrics,
                eventPublisher
        );
    }

    @Test
    void register_shouldGenerateSerialUsernameReturnTenCharRawPasswordAndPersistBcryptHash() {
        when(userRepository.findUsernamesStartingWith("John.Smith"))
                .thenReturn(List.of("John.Smith", "John.Smith1"));
        when(traineeRepository.save(any(Trainee.class))).thenAnswer(inv -> {
            Trainee t = inv.getArgument(0);
            t.setId(10L);
            return t;
        });

        RegistrationResponse res = traineeService.register(
                new TraineeRegistrationRequest("John", "Smith", LocalDate.of(1998, 5, 15), "123 Main St")
        );

        assertEquals("John.Smith2", res.username());
        assertNotNull(res.password());
        assertEquals(10, res.password().length());

        ArgumentCaptor<Trainee> captor = ArgumentCaptor.forClass(Trainee.class);
        verify(traineeRepository).save(captor.capture());
        String storedPassword = captor.getValue().getUser().getPassword();
        assertNotEquals(res.password(), storedPassword);
        assertEquals(60, storedPassword.length());
        assertTrue(storedPassword.startsWith("$2a$"));
        assertTrue(passwordEncoder.matches(res.password(), storedPassword));
    }

    @Test
    void getProfile_shouldReturnMappedProfileOrThrowNotFound() {
        Trainee existing = buildTrainee(1L, "John.Smith", true);
        existing.getTrainers().add(buildTrainer(1L, "Mike.Brown"));
        when(traineeRepository.findByUsername("John.Smith")).thenReturn(Optional.of(existing));

        TraineeProfileResponse profile = traineeService.getProfile("John.Smith");

        assertEquals("John", profile.firstName());
        assertEquals(1, profile.trainers().size());
        assertEquals("Mike.Brown", profile.trainers().get(0).username());

        when(traineeRepository.findByUsername("Missing")).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> traineeService.getProfile("Missing"));
    }

    @Test
    void updateProfile_shouldEnforceImmutableUsernameAndUpdateFields() {
        Trainee existing = buildTrainee(1L, "John.Smith", true);
        when(traineeRepository.findByUsername("John.Smith")).thenReturn(Optional.of(existing));
        when(traineeRepository.save(existing)).thenReturn(existing);

        UpdateTraineeResponse updated = traineeService.updateProfile(
                "John.Smith",
                new UpdateTraineeRequest("John.Smith", "Johnny", "Smithson", LocalDate.of(1999, 1, 1), "456 Oak Ave", false)
        );

        assertEquals("John.Smith", updated.username());
        assertEquals("Johnny", updated.firstName());
        assertFalse(updated.isActive());

        assertThrows(ValidationException.class, () -> traineeService.updateProfile(
                "John.Smith",
                new UpdateTraineeRequest("Other.User", "Johnny", "Smithson", null, null, true)
        ));
    }

    @Test
    void updateActivationStatus_shouldBeNonIdempotent() {
        Trainee existing = buildTrainee(1L, "John.Smith", true);
        when(traineeRepository.findByUsername("John.Smith")).thenReturn(Optional.of(existing));
        when(traineeRepository.save(existing)).thenReturn(existing);

        assertThrows(InvalidStateException.class,
                () -> traineeService.updateActivationStatus("John.Smith", new ActivationStatusRequest(true)));

        traineeService.updateActivationStatus("John.Smith", new ActivationStatusRequest(false));
        assertFalse(existing.getUser().getIsActive());

        assertThrows(InvalidStateException.class,
                () -> traineeService.updateActivationStatus("John.Smith", new ActivationStatusRequest(false)));
    }

    @Test
    void deleteProfile_shouldClearTrainersHardDeleteAndPublishDeleteEvents() {
        Trainee existing = buildTrainee(1L, "John.Smith", true);
        Trainer trainer = buildTrainer(1L, "Mike.Brown");
        existing.getTrainers().add(trainer);
        Training training = new Training(10L, existing, trainer, "HIIT", trainer.getSpecialization(), LocalDate.of(2026, 6, 5), 45);
        existing.getTrainings().add(training);
        when(traineeRepository.findByUsername("John.Smith")).thenReturn(Optional.of(existing));

        traineeService.deleteProfile("John.Smith");

        assertTrue(existing.getTrainers().isEmpty());
        verify(traineeRepository).delete(existing);

        ArgumentCaptor<WorkloadEvent> eventCaptor = ArgumentCaptor.forClass(WorkloadEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertEquals(WorkloadActionType.DELETE, eventCaptor.getValue().request().actionType());
        assertEquals("Mike.Brown", eventCaptor.getValue().request().trainerUsername());
        assertEquals(45, eventCaptor.getValue().request().trainingDuration());
    }

    @Test
    void updateTrainersList_shouldReplaceTrainersAndValidateMissing() {
        Trainee existing = buildTrainee(1L, "John.Smith", true);
        Trainer t1 = buildTrainer(1L, "Mike.Brown");
        when(traineeRepository.findByUsername("John.Smith")).thenReturn(Optional.of(existing));
        when(trainerRepository.findByUsernames(Set.of("Mike.Brown"))).thenReturn(List.of(t1));
        when(traineeRepository.save(existing)).thenReturn(existing);

        List<TrainerSummaryResponse> result = traineeService.updateTrainersList(
                "John.Smith",
                new UpdateTraineeTrainersRequest("John.Smith", List.of("Mike.Brown"))
        );

        assertEquals(1, result.size());
        assertEquals("Mike.Brown", result.get(0).username());

        when(trainerRepository.findByUsernames(Set.of("Mike.Brown", "Missing"))).thenReturn(List.of(t1));
        assertThrows(EntityNotFoundException.class, () -> traineeService.updateTrainersList(
                "John.Smith",
                new UpdateTraineeTrainersRequest("John.Smith", List.of("Mike.Brown", "Missing"))
        ));
    }

    @Test
    void getUnassignedActiveTrainers_shouldReturnMappedTrainers() {
        Trainee existing = buildTrainee(1L, "John.Smith", true);
        when(traineeRepository.findByUsername("John.Smith")).thenReturn(Optional.of(existing));
        when(trainerRepository.findUnassignedActiveByTraineeUsername("John.Smith"))
                .thenReturn(List.of(buildTrainer(1L, "Sara.Lee")));

        List<TrainerSummaryResponse> res = traineeService.getUnassignedActiveTrainers("John.Smith");

        assertEquals(1, res.size());
        assertEquals("Sara.Lee", res.get(0).username());
    }

    private Trainee buildTrainee(Long id, String username, boolean active) {
        User user = new User(id, "John", "Smith", username, "pass123456", active);
        return new Trainee(id, LocalDate.of(1998, 5, 15), "123 Main St", user);
    }

    private Trainer buildTrainer(Long id, String username) {
        User user = new User(id + 100, "Trainer", "One", username, "pass123456", true);
        return new Trainer(id, new TrainingType(1L, "FITNESS"), user);
    }
}
