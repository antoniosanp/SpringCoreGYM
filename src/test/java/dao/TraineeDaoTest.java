package dao;

import domain.Trainee;
import domain.User;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TraineeDaoTest {

    @Mock
    private EntityManager entityManager;

    @Mock
    private TypedQuery<Trainee> query;

    private TraineeDao traineeDao;

    @BeforeEach
    void setUp() {
        traineeDao = new TraineeDao();
        traineeDao.setEntityManager(entityManager);
    }

    @Test
    void save_shouldPersistNewMergeExistingAndRejectNull() {
        assertThrows(IllegalArgumentException.class, () -> traineeDao.save(null));

        Trainee newTrainee = new Trainee(null, LocalDate.of(2000, 1, 1), "Main St",
                new User(null, "John", "Smith", "John.Smith", "pass123456", true));
        Trainee persisted = traineeDao.save(newTrainee);
        assertSame(newTrainee, persisted);
        verify(entityManager).persist(newTrainee);

        Trainee existing = new Trainee(1L, LocalDate.of(2000, 1, 1), "Main St",
                new User(1L, "John", "Smith", "John.Smith", "pass123456", true));
        when(entityManager.merge(existing)).thenReturn(existing);
        Trainee merged = traineeDao.save(existing);
        assertSame(existing, merged);
        verify(entityManager).merge(existing);
    }

    @Test
    void findByIdAndFindByUsername_shouldReturnExpectedResults() {
        Trainee trainee = new Trainee(1L, null, null,
                new User(1L, "John", "Smith", "John.Smith", "pass123456", true));
        when(entityManager.find(Trainee.class, 1L)).thenReturn(trainee);
        assertEquals(Optional.of(trainee), traineeDao.findById(1L));

        when(entityManager.createQuery(anyString(), eq(Trainee.class))).thenReturn(query);
        when(query.setParameter("username", "John.Smith")).thenReturn(query);
        when(query.getResultList()).thenReturn(List.of(trainee));

        Optional<Trainee> byUsername = traineeDao.findByUsername("John.Smith");
        assertTrue(byUsername.isPresent());
        assertEquals(1L, byUsername.get().getId());
    }

    @Test
    void delete_shouldHandleManagedDetachedAndNullTrainee() {
        assertThrows(IllegalArgumentException.class, () -> traineeDao.delete(null));

        Trainee managed = new Trainee(1L, null, null,
                new User(1L, "John", "Smith", "John.Smith", "pass123456", true));
        when(entityManager.contains(managed)).thenReturn(true);
        traineeDao.delete(managed);
        verify(entityManager).remove(managed);

        Trainee detached = new Trainee(2L, null, null,
                new User(2L, "Jane", "Doe", "Jane.Doe", "pass123456", true));
        when(entityManager.contains(detached)).thenReturn(false);
        when(entityManager.merge(detached)).thenReturn(detached);
        traineeDao.delete(detached);
        verify(entityManager).merge(detached);
        verify(entityManager).remove(detached);
    }
}
