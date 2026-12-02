package facade;

import domain.Trainee;
import domain.Trainer;
import domain.Training;
import domain.TrainingType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import service.TraineeService;
import service.TrainerService;
import service.TrainingService;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GymFacadeTest {

    @Mock
    private TraineeService traineeService;

    @Mock
    private TrainerService trainerService;

    @Mock
    private TrainingService trainingService;

    private GymFacade gymFacade;

    @BeforeEach
    void setUp() {
        // Verifies constructor-based injection of all three services
        gymFacade = new GymFacade(traineeService, trainerService, trainingService);
    }

    @Test
    void facade_shouldDelegateAllOperationsToUnderlyingServices() {
        Trainee trainee = new Trainee(1L, "John", "Smith", "John.Smith", "pass123456", true,
                LocalDate.of(2000, 1, 1), "123 Main St");
        when(traineeService.create(trainee)).thenReturn(trainee);
        when(traineeService.update(trainee)).thenReturn(trainee);
        when(traineeService.selectById(1L)).thenReturn(Optional.of(trainee));
        when(traineeService.selectAll()).thenReturn(List.of(trainee));
        when(traineeService.delete(1L)).thenReturn(true);

        assertEquals(trainee, gymFacade.createTrainee(trainee));
        assertEquals(trainee, gymFacade.updateTrainee(trainee));
        assertTrue(gymFacade.selectTraineeById(1L).isPresent());
        assertEquals(1, gymFacade.selectAllTrainees().size());
        assertTrue(gymFacade.deleteTrainee(1L));

        Trainer trainer = new Trainer(1L, "Michael", "Brown", "Michael.Brown", "pass123456", true, TrainingType.FITNESS);
        when(trainerService.create(trainer)).thenReturn(trainer);
        when(trainerService.update(trainer)).thenReturn(trainer);
        when(trainerService.selectById(1L)).thenReturn(Optional.of(trainer));
        when(trainerService.selectAll()).thenReturn(List.of(trainer));

        assertEquals(trainer, gymFacade.createTrainer(trainer));
        assertEquals(trainer, gymFacade.updateTrainer(trainer));
        assertTrue(gymFacade.selectTrainerById(1L).isPresent());
        assertEquals(1, gymFacade.selectAllTrainers().size());

        Training training = new Training(1L, 1L, 1L, "Strength Session", TrainingType.RESISTANCE,
                LocalDate.of(2026, 3, 15), Duration.ofHours(1));
        when(trainingService.create(training)).thenReturn(training);
        when(trainingService.selectById(1L)).thenReturn(Optional.of(training));
        when(trainingService.selectAll()).thenReturn(List.of(training));

        assertEquals(training, gymFacade.createTraining(training));
        assertTrue(gymFacade.selectTrainingById(1L).isPresent());
        assertEquals(1, gymFacade.selectAllTrainings().size());
    }
}
