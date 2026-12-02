package dao;

import domain.Training;
import domain.TrainingType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class TrainingDaoTest {

    private TrainingDao trainingDao;
    private Map<Long, Training> storage;

    @BeforeEach
    void setUp() {
        storage = new HashMap<>();
        trainingDao = new TrainingDao();
        trainingDao.setStorage(storage);
    }

    @Test
    void calculateNextId_shouldReturnOneWhenEmptyAndMaxPlusOneWhenPopulated() {
        assertEquals(1L, trainingDao.calculateNextId());

        storage.put(3L, new Training());
        storage.put(10L, new Training());

        assertEquals(11L, trainingDao.calculateNextId());
    }

    @Test
    void saveAndFind_shouldStoreAndRetrieveTrainings() {
        Training training = new Training(null, 1L, 1L, "Morning Yoga", TrainingType.YOGA,
                LocalDate.of(2026, 4, 1), Duration.ofMinutes(60));

        Training saved = trainingDao.save(training);
        assertEquals(1L, saved.getId());

        Optional<Training> found = trainingDao.findById(1L);
        assertTrue(found.isPresent());
        assertEquals("Morning Yoga", found.get().getName());

        List<Training> all = trainingDao.findAll();
        assertEquals(1, all.size());
    }

    @Test
    void save_shouldThrowExceptionWhenTrainingIsNull() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> trainingDao.save(null));
        assertEquals("Training cannot be null", ex.getMessage());
    }
}
