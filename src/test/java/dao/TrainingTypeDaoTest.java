package dao;

import domain.TrainingType;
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
class TrainingTypeDaoTest {

    @Mock
    private EntityManager entityManager;

    @Mock
    private TypedQuery<TrainingType> query;

    private TrainingTypeDao trainingTypeDao;

    @BeforeEach
    void setUp() {
        trainingTypeDao = new TrainingTypeDao();
        trainingTypeDao.setEntityManager(entityManager);
    }

    @Test
    void findById_shouldReturnOptionalFromEntityManager() {
        TrainingType fitness = new TrainingType(1L, "FITNESS");
        when(entityManager.find(TrainingType.class, 1L)).thenReturn(fitness);
        when(entityManager.find(TrainingType.class, 99L)).thenReturn(null);

        assertEquals(Optional.of(fitness), trainingTypeDao.findById(1L));
        assertTrue(trainingTypeDao.findById(99L).isEmpty());
    }

    @Test
    void findByName_shouldReturnEmptyOnNullOrBlankAndTrimWhenValid() {
        assertTrue(trainingTypeDao.findByName(null).isEmpty());
        assertTrue(trainingTypeDao.findByName("   ").isEmpty());
        verifyNoInteractions(entityManager);

        TrainingType yoga = new TrainingType(2L, "YOGA");
        when(entityManager.createQuery(anyString(), eq(TrainingType.class))).thenReturn(query);
        when(query.setParameter("name", "yoga")).thenReturn(query);
        when(query.getResultList()).thenReturn(List.of(yoga));

        Optional<TrainingType> found = trainingTypeDao.findByName("  yoga  ");
        assertTrue(found.isPresent());
        assertEquals("YOGA", found.get().getTrainingTypeName());
    }

    @Test
    void findAll_shouldReturnAllTrainingTypes() {
        List<TrainingType> types = List.of(new TrainingType(1L, "FITNESS"), new TrainingType(2L, "YOGA"));
        when(entityManager.createQuery(anyString(), eq(TrainingType.class))).thenReturn(query);
        when(query.getResultList()).thenReturn(types);

        assertEquals(2, trainingTypeDao.findAll().size());
    }
}
