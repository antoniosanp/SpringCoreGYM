package facade;

import domain.Trainee;
import domain.Trainer;
import domain.Training;
import domain.TrainingType;
import domain.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import service.TraineeService;
import service.TrainerService;
import service.TrainingService;

import java.time.LocalDate;
import java.util.List;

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
        gymFacade = new GymFacade(traineeService, trainerService, trainingService);
    }

    @Test
    void facade_shouldDelegateAll18OperationsToUnderlyingServices() {
        Trainee trainee = new Trainee(1L, LocalDate.of(2000, 1, 1), "123 Main St",
                new User(1L, "John", "Smith", "John.Smith", "pass123456", true));
        Trainer trainer = new Trainer(1L, new TrainingType(1L, "FITNESS"),
                new User(2L, "Michael", "Brown", "Michael.Brown", "pass654321", true));
        Training training = new Training(1L, trainee, trainer, "Strength",
                new TrainingType(1L, "FITNESS"), LocalDate.of(2026, 3, 15), 60);

        when(trainerService.create(trainer, "FITNESS")).thenReturn(trainer);
        when(traineeService.create(trainee)).thenReturn(trainee);
        when(traineeService.matchCredentials("John.Smith", "pass123456")).thenReturn(true);
        when(trainerService.matchCredentials("Michael.Brown", "pass654321")).thenReturn(true);
        when(trainerService.selectByUsername("Michael.Brown", "pass654321")).thenReturn(trainer);
        when(traineeService.selectByUsername("John.Smith", "pass123456")).thenReturn(trainee);
        when(trainerService.update("Michael.Brown", "pass654321", trainer, "FITNESS")).thenReturn(trainer);
        when(traineeService.update("John.Smith", "pass123456", trainee)).thenReturn(trainee);
        when(traineeService.activate("John.Smith", "pass123456")).thenReturn(trainee);
        when(traineeService.deactivate("John.Smith", "pass123456")).thenReturn(trainee);
        when(trainerService.activate("Michael.Brown", "pass654321")).thenReturn(trainer);
        when(trainerService.deactivate("Michael.Brown", "pass654321")).thenReturn(trainer);
        when(trainingService.getTraineeTrainings("John.Smith", "pass123456", null, null, null, null))
                .thenReturn(List.of(training));
        when(trainingService.getTrainerTrainings("Michael.Brown", "pass654321", null, null, null))
                .thenReturn(List.of(training));
        when(trainingService.addTraining("John.Smith", "pass123456", "John.Smith", "Michael.Brown",
                "Strength", "FITNESS", LocalDate.of(2026, 3, 15), 60)).thenReturn(training);
        when(trainerService.getUnassignedTrainers("John.Smith", "pass123456")).thenReturn(List.of(trainer));
        when(traineeService.updateTrainersList("John.Smith", "pass123456", List.of("Michael.Brown")))
                .thenReturn(trainee);

        assertEquals(trainer, gymFacade.createTrainer(trainer, "FITNESS"));
        assertEquals(trainee, gymFacade.createTrainee(trainee));
        assertTrue(gymFacade.matchTraineeCredentials("John.Smith", "pass123456"));
        assertTrue(gymFacade.matchTrainerCredentials("Michael.Brown", "pass654321"));
        assertEquals(trainer, gymFacade.selectTrainerByUsername("Michael.Brown", "pass654321"));
        assertEquals(trainee, gymFacade.selectTraineeByUsername("John.Smith", "pass123456"));

        gymFacade.changeTraineePassword("John.Smith", "pass123456", "newPass123");
        verify(traineeService).changePassword("John.Smith", "pass123456", "newPass123");

        gymFacade.changeTrainerPassword("Michael.Brown", "pass654321", "newPass456");
        verify(trainerService).changePassword("Michael.Brown", "pass654321", "newPass456");

        assertEquals(trainer, gymFacade.updateTrainer("Michael.Brown", "pass654321", trainer, "FITNESS"));
        assertEquals(trainee, gymFacade.updateTrainee("John.Smith", "pass123456", trainee));
        assertEquals(trainee, gymFacade.activateTrainee("John.Smith", "pass123456"));
        assertEquals(trainee, gymFacade.deactivateTrainee("John.Smith", "pass123456"));
        assertEquals(trainer, gymFacade.activateTrainer("Michael.Brown", "pass654321"));
        assertEquals(trainer, gymFacade.deactivateTrainer("Michael.Brown", "pass654321"));

        gymFacade.deleteTraineeByUsername("John.Smith", "pass123456");
        verify(traineeService).deleteByUsername("John.Smith", "pass123456");

        assertEquals(1, gymFacade.getTraineeTrainings("John.Smith", "pass123456", null, null, null, null).size());
        assertEquals(1, gymFacade.getTrainerTrainings("Michael.Brown", "pass654321", null, null, null).size());
        assertEquals(training, gymFacade.addTraining("John.Smith", "pass123456", "John.Smith", "Michael.Brown",
                "Strength", "FITNESS", LocalDate.of(2026, 3, 15), 60));
        assertEquals(1, gymFacade.getUnassignedTrainers("John.Smith", "pass123456").size());
        assertEquals(trainee, gymFacade.updateTraineeTrainersList("John.Smith", "pass123456", List.of("Michael.Brown")));
    }
}
