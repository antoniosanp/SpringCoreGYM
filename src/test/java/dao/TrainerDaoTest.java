package dao;

import domain.Trainer;
import domain.TrainingType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class TrainerDaoTest {

    private TrainerDao trainerDao;
    private Map<Long, Trainer> storage;

    @BeforeEach
    void setUp() {
        storage = new HashMap<>();
        trainerDao = new TrainerDao();
        trainerDao.setStorage(storage);
    }

    @Test
    void calculateNextId_shouldReturnOneWhenEmptyAndMaxPlusOneWhenPopulated() {
        assertEquals(1L, trainerDao.calculateNextId());

        storage.put(2L, new Trainer());
        storage.put(7L, new Trainer());

        assertEquals(8L, trainerDao.calculateNextId());
    }

    @Test
    void saveAndFind_shouldStoreUpdateAndRetrieveTrainers() {
        Trainer trainer = new Trainer(null, "Michael", "Brown", "Michael.Brown", "pass123456", true, TrainingType.FITNESS);

        Trainer saved = trainerDao.save(trainer);
        assertEquals(1L, saved.getId());

        Optional<Trainer> found = trainerDao.findById(1L);
        assertTrue(found.isPresent());
        assertEquals(TrainingType.FITNESS, found.get().getSpecialization());

        List<Trainer> all = trainerDao.findAll();
        assertEquals(1, all.size());
    }

    @Test
    void save_shouldThrowExceptionWhenTrainerIsNull() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> trainerDao.save(null));
        assertEquals("Trainer cannot be null", ex.getMessage());
    }
}
