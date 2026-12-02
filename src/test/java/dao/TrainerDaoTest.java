package dao;

import domain.Trainer;
import domain.TrainingType;
import domain.User;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TrainerDaoTest {

    @Mock
    private EntityManager entityManager;

    @Mock
    private TypedQuery<Trainer> query;

    private TrainerDao trainerDao;

    @BeforeEach
    void setUp() {
        trainerDao = new TrainerDao();
        trainerDao.setEntityManager(entityManager);
    }

    @Test
    void save_shouldPersistNewMergeExistingAndRejectNull() {
        assertThrows(IllegalArgumentException.class, () -> trainerDao.save(null));

        Trainer newTrainer = new Trainer(null, new TrainingType(1L, "FITNESS"),
                new User(null, "Mike", "Brown", "Mike.Brown", "pass123456", true));
        assertSame(newTrainer, trainerDao.save(newTrainer));
        verify(entityManager).persist(newTrainer);

        Trainer existing = new Trainer(1L, new TrainingType(1L, "FITNESS"),
                new User(1L, "Mike", "Brown", "Mike.Brown", "pass123456", true));
        when(entityManager.merge(existing)).thenReturn(existing);
        assertSame(existing, trainerDao.save(existing));
        verify(entityManager).merge(existing);
    }

    @Test
    void findByIdAndFindByUsername_shouldReturnExpectedResults() {
        Trainer trainer = new Trainer(1L, new TrainingType(1L, "FITNESS"),
                new User(1L, "Mike", "Brown", "Mike.Brown", "pass123456", true));
        when(entityManager.find(Trainer.class, 1L)).thenReturn(trainer);
        assertEquals(Optional.of(trainer), trainerDao.findById(1L));

        when(entityManager.createQuery(anyString(), eq(Trainer.class))).thenReturn(query);
        when(query.setParameter("username", "Mike.Brown")).thenReturn(query);
        when(query.getResultList()).thenReturn(List.of(trainer));

        assertTrue(trainerDao.findByUsername("Mike.Brown").isPresent());
    }

    @Test
    void findByUsernames_shouldReturnEmptyForNullOrEmptyAndQueryWhenPresent() {
        assertTrue(trainerDao.findByUsernames(null).isEmpty());
        assertTrue(trainerDao.findByUsernames(List.of()).isEmpty());
        verifyNoInteractions(entityManager);

        Trainer trainer = new Trainer(1L, new TrainingType(1L, "FITNESS"),
                new User(1L, "Mike", "Brown", "Mike.Brown", "pass123456", true));
        List<String> usernames = List.of("Mike.Brown");
        when(entityManager.createQuery(anyString(), eq(Trainer.class))).thenReturn(query);
        when(query.setParameter("usernames", usernames)).thenReturn(query);
        when(query.getResultList()).thenReturn(List.of(trainer));

        assertEquals(1, trainerDao.findByUsernames(usernames).size());
    }

    @Test
    void findUnassignedByTraineeUsername_shouldExecuteQueryWithTraineeUsername() {
        Trainer trainer = new Trainer(2L, new TrainingType(2L, "YOGA"),
                new User(2L, "Sara", "Lee", "Sara.Lee", "pass123456", true));
        when(entityManager.createQuery(anyString(), eq(Trainer.class))).thenReturn(query);
        when(query.setParameter("traineeUsername", "John.Smith")).thenReturn(query);
        when(query.getResultList()).thenReturn(List.of(trainer));

        List<Trainer> unassigned = trainerDao.findUnassignedByTraineeUsername("John.Smith");
        assertEquals(1, unassigned.size());
        assertEquals("Sara.Lee", unassigned.get(0).getUser().getUsername());
    }
}
