package dao;

import domain.Trainee;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class TraineeDaoTest {

    private TraineeDao traineeDao;
    private Map<Long, Trainee> storage;

    @BeforeEach
    void setUp() {
        storage = new HashMap<>();
        traineeDao = new TraineeDao();
        traineeDao.setStorage(storage);
    }

    @Test
    void calculateNextId_shouldReturnOneWhenEmptyAndMaxPlusOneWhenPopulated() {
        // Mathematical calculation of next ID: 1 when empty, max + 1 when populated
        assertEquals(1L, traineeDao.calculateNextId());

        storage.put(1L, new Trainee());
        storage.put(5L, new Trainee());

        assertEquals(6L, traineeDao.calculateNextId());
    }

    @Test
    void save_shouldAssignIdWhenNullAndUpdateWhenIdExists() {
        Trainee trainee = new Trainee(null, "John", "Smith", "John.Smith", "1234567890", true,
                LocalDate.of(1999, 1, 10), "123 Main St");

        Trainee saved = traineeDao.save(trainee);
        assertEquals(1L, saved.getId());
        assertEquals(1, storage.size());

        // Update existing trainee
        saved.setAddress("456 Oak Ave");
        Trainee updated = traineeDao.save(saved);
        assertEquals(1L, updated.getId());
        assertEquals("456 Oak Ave", storage.get(1L).getAddress());
        assertEquals(1, storage.size());
    }

    @Test
    void save_shouldThrowExceptionWhenTraineeIsNull() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> traineeDao.save(null));
        assertEquals("Trainee cannot be null", ex.getMessage());
    }

    @Test
    void findByIdAndFindAll_shouldReturnStoredTrainees() {
        Trainee t1 = new Trainee(1L, "John", "Smith", "John.Smith", "1234567890", true,
                LocalDate.of(1999, 1, 10), "123 Main St");
        Trainee t2 = new Trainee(2L, "Jane", "Doe", "Jane.Doe", "0987654321", true,
                LocalDate.of(2000, 5, 20), "742 Evergreen Terrace");
        traineeDao.save(t1);
        traineeDao.save(t2);

        Optional<Trainee> found = traineeDao.findById(1L);
        assertTrue(found.isPresent());
        assertEquals("John.Smith", found.get().getUserName());
        assertTrue(traineeDao.findById(99L).isEmpty());

        List<Trainee> all = traineeDao.findAll();
        assertEquals(2, all.size());
    }

    @Test
    void delete_shouldRemoveTraineeAndReturnTrueIfExisted() {
        Trainee t1 = new Trainee(1L, "John", "Smith", "John.Smith", "1234567890", true,
                LocalDate.of(1999, 1, 10), "123 Main St");
        traineeDao.save(t1);

        assertTrue(traineeDao.delete(1L));
        assertFalse(traineeDao.delete(1L));
        assertTrue(traineeDao.findById(1L).isEmpty());
    }
}
