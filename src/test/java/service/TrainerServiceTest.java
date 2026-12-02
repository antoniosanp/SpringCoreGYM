package service;

import dao.TraineeDao;
import dao.TrainerDao;
import domain.Trainee;
import domain.Trainer;
import domain.TrainingType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import util.CredentialsGenerator;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TrainerServiceTest {

    @Mock
    private TrainerDao trainerDao;

    @Mock
    private TraineeDao traineeDao;

    private TrainerService trainerService;

    @BeforeEach
    void setUp() {
        trainerService = new TrainerService();
        trainerService.setTrainerDao(trainerDao);
        trainerService.setTraineeDao(traineeDao);
        trainerService.setCredentialsGenerator(new CredentialsGenerator());
    }

    @Test
    void create_shouldCalculateUsernameAndPasswordWhenTraineeWithSameNameExists() {
        Trainee existingTrainee = new Trainee(1L, "Michael", "Brown", "Michael.Brown", "1234567890", true,
                LocalDate.of(1995, 6, 1), "10 Park Ave");
        when(trainerDao.findAll()).thenReturn(List.of());
        when(traineeDao.findAll()).thenReturn(List.of(existingTrainee));
        when(trainerDao.save(any(Trainer.class))).thenAnswer(invocation -> {
            Trainer t = invocation.getArgument(0);
            t.setId(2L);
            return t;
        });

        Trainer newTrainer = new Trainer(null, "Michael", "Brown", null, null, null, TrainingType.YOGA);

        Trainer created = trainerService.create(newTrainer);

        assertEquals(2L, created.getId());
        assertEquals("Michael.Brown1", created.getUserName());
        assertNotNull(created.getPassword());
        assertEquals(10, created.getPassword().length());
        assertTrue(created.getActive());
        verify(trainerDao).save(newTrainer);
    }

    @Test
    void updateAndSelect_shouldUpdateAndRetrieveTrainerProfiles() {
        Trainer existing = new Trainer(1L, "Michael", "Brown", "Michael.Brown", "1234567890", true, TrainingType.ZUMBA);
        when(trainerDao.save(existing)).thenReturn(existing);
        when(trainerDao.findById(1L)).thenReturn(Optional.of(existing));
        when(trainerDao.findAll()).thenReturn(List.of(existing));

        Trainer updated = trainerService.update(existing);
        assertEquals(TrainingType.ZUMBA, updated.getSpecialization());

        Optional<Trainer> selected = trainerService.selectById(1L);
        assertTrue(selected.isPresent());
        assertEquals(1, trainerService.selectAll().size());

        Trainer withoutId = new Trainer(null, "Michael", "Brown", "Michael.Brown", "1234567890", true, TrainingType.ZUMBA);
        assertThrows(IllegalArgumentException.class, () -> trainerService.update(withoutId));
    }
}
