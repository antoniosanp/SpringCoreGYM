package service;

import dao.TrainingDao;
import domain.Training;
import domain.TrainingType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TrainingServiceTest {

    @Mock
    private TrainingDao trainingDao;

    private TrainingService trainingService;

    @BeforeEach
    void setUp() {
        trainingService = new TrainingService();
        trainingService.setTrainingDao(trainingDao);
    }

    @Test
    void createAndSelect_shouldDelegateToTrainingDao() {
        Training training = new Training(null, 1L, 1L, "Cardio Blast", TrainingType.FITNESS,
                LocalDate.of(2026, 5, 10), Duration.ofMinutes(45));
        when(trainingDao.save(training)).thenAnswer(invocation -> {
            training.setId(1L);
            return training;
        });
        when(trainingDao.findById(1L)).thenReturn(Optional.of(training));
        when(trainingDao.findAll()).thenReturn(List.of(training));

        Training created = trainingService.create(training);
        assertEquals(1L, created.getId());
        assertEquals("Cardio Blast", created.getName());

        Optional<Training> found = trainingService.selectById(1L);
        assertTrue(found.isPresent());
        assertEquals(1, trainingService.selectAll().size());

        assertThrows(IllegalArgumentException.class, () -> trainingService.create(null));
    }
}
