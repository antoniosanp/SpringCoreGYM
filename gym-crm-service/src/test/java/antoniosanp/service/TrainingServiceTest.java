package antoniosanp.service;

import antoniosanp.client.dto.WorkloadActionType;
import antoniosanp.domain.Trainee;
import antoniosanp.domain.Trainer;
import antoniosanp.domain.Training;
import antoniosanp.domain.TrainingType;
import antoniosanp.domain.User;
import antoniosanp.dto.request.AddTrainingRequest;
import antoniosanp.dto.response.TraineeTrainingResponse;
import antoniosanp.dto.response.TrainerTrainingResponse;
import antoniosanp.event.WorkloadEvent;
import antoniosanp.exception.EntityNotFoundException;
import antoniosanp.exception.ValidationException;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import antoniosanp.mapper.TrainingMapper;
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
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import antoniosanp.repository.TraineeRepository;
import antoniosanp.repository.TrainerRepository;
import antoniosanp.repository.TrainingRepository;
import antoniosanp.validation.EntityValidator;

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
    private TrainingRepository trainingRepository;

    @Mock
    private TraineeRepository traineeRepository;

    @Mock
    private TrainerRepository trainerRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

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

        GymMetrics gymMetrics = new GymMetrics(new SimpleMeterRegistry(), traineeRepository, trainerRepository);

        trainingService = new TrainingService(
                trainingRepository,
                traineeRepository,
                trainerRepository,
                new TrainingMapper(),
                entityValidator,
                gymMetrics,
                eventPublisher
        );
    }

    @Test
    void addTraining_shouldDeriveTrainingTypeFromTrainerAndLinkTrainee() {
        Trainee trainee = buildTrainee();
        Trainer trainer = buildTrainer();
        when(traineeRepository.findByUsername("John.Smith")).thenReturn(Optional.of(trainee));
        when(trainerRepository.findByUsername("Michael.Brown")).thenReturn(Optional.of(trainer));
        when(trainingRepository.save(any(Training.class))).thenAnswer(inv -> {
            Training t = inv.getArgument(0);
            t.setId(100L);
            return t;
        });

        trainingService.addTraining(new AddTrainingRequest(
                "John.Smith", "Michael.Brown", "HIIT Blast", LocalDate.of(2026, 6, 15), 45
        ));

        ArgumentCaptor<Training> captor = ArgumentCaptor.forClass(Training.class);
        verify(trainingRepository).save(captor.capture());
        assertEquals("FITNESS", captor.getValue().getTrainingType().getTrainingTypeName());
        assertTrue(trainee.getTrainers().contains(trainer));
        verify(traineeRepository).save(trainee);

        ArgumentCaptor<WorkloadEvent> eventCaptor = ArgumentCaptor.forClass(WorkloadEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertEquals(WorkloadActionType.ADD, eventCaptor.getValue().request().actionType());
        assertEquals("Michael.Brown", eventCaptor.getValue().request().trainerUsername());
        assertEquals(45, eventCaptor.getValue().request().trainingDuration());
    }

    @Test
    void addTraining_shouldThrowNotFoundWhenTraineeOrTrainerMissing() {
        when(traineeRepository.findByUsername("Missing")).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> trainingService.addTraining(
                new AddTrainingRequest("Missing", "Michael.Brown", "HIIT", LocalDate.of(2026, 6, 1), 30)
        ));
    }

    @Test
    @SuppressWarnings("unchecked")
    void getTraineeTrainings_shouldValidateDateRangeAndMapResults() {
        assertThrows(ValidationException.class, () -> trainingService.getTraineeTrainings(
                "John.Smith", LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 1), null, null
        ));

        Trainee trainee = buildTrainee();
        Trainer trainer = buildTrainer();
        Training training = new Training(1L, trainee, trainer, "HIIT", trainer.getSpecialization(), LocalDate.of(2026, 6, 5), 45);
        when(traineeRepository.findByUsername("John.Smith")).thenReturn(Optional.of(trainee));
        when(trainingRepository.findAll(any(Specification.class), any(Sort.class))).thenReturn(List.of(training));

        List<TraineeTrainingResponse> res = trainingService.getTraineeTrainings(
                "John.Smith", LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 30), "Michael", "FITNESS"
        );

        assertEquals(1, res.size());
        assertEquals("Michael Brown", res.get(0).trainerName());
    }

    @Test
    @SuppressWarnings("unchecked")
    void getTrainerTrainings_shouldMapResults() {
        Trainee trainee = buildTrainee();
        Trainer trainer = buildTrainer();
        Training training = new Training(1L, trainee, trainer, "HIIT", trainer.getSpecialization(), LocalDate.of(2026, 6, 5), 45);
        when(trainerRepository.findByUsername("Michael.Brown")).thenReturn(Optional.of(trainer));
        when(trainingRepository.findAll(any(Specification.class), any(Sort.class))).thenReturn(List.of(training));

        List<TrainerTrainingResponse> res = trainingService.getTrainerTrainings(
                "Michael.Brown", null, null, "John"
        );

        assertEquals(1, res.size());
        assertEquals("John Smith", res.get(0).traineeName());
    }

    private Trainee buildTrainee() {
        return new Trainee(1L, LocalDate.of(1998, 5, 15), "123 Main St",
                new User(1L, "John", "Smith", "John.Smith", "pass123456", true));
    }

    private Trainer buildTrainer() {
        return new Trainer(2L, new TrainingType(1L, "FITNESS"),
                new User(2L, "Michael", "Brown", "Michael.Brown", "pass123456", true));
    }
}
