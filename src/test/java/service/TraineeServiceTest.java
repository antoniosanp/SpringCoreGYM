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
class TraineeServiceTest {

    @Mock
    private TraineeDao traineeDao;

    @Mock
    private TrainerDao trainerDao;

    private TraineeService traineeService;

    @BeforeEach
    void setUp() {
        traineeService = new TraineeService();
        traineeService.setTraineeDao(traineeDao);
        traineeService.setTrainerDao(trainerDao);
        traineeService.setCredentialsGenerator(new CredentialsGenerator());
    }

    @Test
    void create_shouldCalculateBaseUsernameAndTenCharPasswordWhenNoCollisionExists() {
        when(traineeDao.findAll()).thenReturn(List.of());
        when(trainerDao.findAll()).thenReturn(List.of());
        when(traineeDao.save(any(Trainee.class))).thenAnswer(invocation -> {
            Trainee t = invocation.getArgument(0);
            t.setId(1L);
            return t;
        });

        Trainee newTrainee = new Trainee(null, "John", "Smith", null, null, null,
                LocalDate.of(2001, 4, 12), "123 Main St");

        Trainee created = traineeService.create(newTrainee);

        assertEquals(1L, created.getId());
        assertEquals("John.Smith", created.getUserName());
        assertNotNull(created.getPassword());
        assertEquals(10, created.getPassword().length());
        assertTrue(created.getActive());
        verify(traineeDao).save(newTrainee);
    }

    @Test
    void create_shouldCalculateSerialUsernameWhenCollisionExistsInTraineeOrTrainerStorage() {
        Trainee existingTrainee = new Trainee(1L, "John", "Smith", "John.Smith", "1234567890", true,
                LocalDate.of(1999, 1, 1), "10 First St");
        Trainer existingTrainer = new Trainer(1L, "John", "Smith", "John.Smith1", "abcdefghij", true, TrainingType.FITNESS);

        when(traineeDao.findAll()).thenReturn(List.of(existingTrainee));
        when(trainerDao.findAll()).thenReturn(List.of(existingTrainer));
        when(traineeDao.save(any(Trainee.class))).thenAnswer(invocation -> {
            Trainee t = invocation.getArgument(0);
            t.setId(10L);
            return t;
        });

        Trainee newTrainee = new Trainee(null, "John", "Smith", null, null, null,
                LocalDate.of(2001, 4, 12), "45 Second St");

        Trainee created = traineeService.create(newTrainee);

        assertEquals(10L, created.getId());
        assertEquals("John.Smith2", created.getUserName());
        assertNotNull(created.getPassword());
        assertEquals(10, created.getPassword().length());
        assertTrue(created.getActive());
        verify(traineeDao).save(newTrainee);
    }

    @Test
    void update_shouldUpdateExistingTraineeAndThrowWhenIdIsNull() {
        Trainee existing = new Trainee(1L, "John", "Smith", "John.Smith", "1234567890", true,
                LocalDate.of(1999, 1, 1), "Updated Address");
        when(traineeDao.save(existing)).thenReturn(existing);

        Trainee updated = traineeService.update(existing);
        assertEquals("Updated Address", updated.getAddress());
        verify(traineeDao).save(existing);

        Trainee withoutId = new Trainee(null, "John", "Smith", "John.Smith", "1234567890", true,
                LocalDate.of(1999, 1, 1), "No ID");
        assertThrows(IllegalArgumentException.class, () -> traineeService.update(withoutId));
    }

    @Test
    void deleteAndSelect_shouldDelegateToTraineeDao() {
        Trainee existing = new Trainee(1L, "John", "Smith", "John.Smith", "1234567890", true,
                LocalDate.of(1999, 1, 1), "123 Main St");
        when(traineeDao.findById(1L)).thenReturn(Optional.of(existing));
        when(traineeDao.findAll()).thenReturn(List.of(existing));
        when(traineeDao.delete(1L)).thenReturn(true);

        Optional<Trainee> found = traineeService.selectById(1L);
        assertTrue(found.isPresent());
        assertEquals("John.Smith", found.get().getUserName());

        List<Trainee> all = traineeService.selectAll();
        assertEquals(1, all.size());

        assertTrue(traineeService.delete(1L));
        verify(traineeDao).delete(1L);
    }
}
