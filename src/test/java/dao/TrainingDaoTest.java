package dao;

import domain.Trainee;
import domain.Trainer;
import domain.Training;
import domain.TrainingType;
import domain.User;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Fetch;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TrainingDaoTest {

    @Mock
    private EntityManager entityManager;

    @Mock
    private CriteriaBuilder cb;

    @Mock
    private CriteriaQuery<Training> cq;

    @Mock
    private Root<Training> root;

    @Mock
    private Fetch<Object, Object> fetch;

    @Mock
    private Join<Object, Object> join;

    @Mock
    private Path<Object> path;

    @Mock
    private Expression<String> stringExpr;

    @Mock
    private Predicate predicate;

    @Mock
    private Order order;

    @Mock
    private TypedQuery<Training> typedQuery;

    private TrainingDao trainingDao;

    @BeforeEach
    void setUp() {
        trainingDao = new TrainingDao();
        trainingDao.setEntityManager(entityManager);
    }

    @Test
    void saveAndFindById_shouldPersistMergeRejectNullAndFind() {
        assertThrows(IllegalArgumentException.class, () -> trainingDao.save(null));

        TrainingType fitness = new TrainingType(1L, "FITNESS");
        Trainee trainee = new Trainee(1L, null, null, new User(1L, "John", "Smith", "John.Smith", "pass123456", true));
        Trainer trainer = new Trainer(1L, fitness, new User(2L, "Mike", "Brown", "Mike.Brown", "pass654321", true));

        Training newTraining = new Training(null, trainee, trainer, "Cardio", fitness, LocalDate.now(), 45);
        assertSame(newTraining, trainingDao.save(newTraining));
        verify(entityManager).persist(newTraining);

        Training existing = new Training(10L, trainee, trainer, "Cardio", fitness, LocalDate.now(), 45);
        when(entityManager.merge(existing)).thenReturn(existing);
        assertSame(existing, trainingDao.save(existing));
        verify(entityManager).merge(existing);

        when(entityManager.find(Training.class, 10L)).thenReturn(existing);
        assertEquals(Optional.of(existing), trainingDao.findById(10L));
    }

    @Test
    void findByTraineeUsernameAndCriteria_shouldBuildAllPredicatesAndExecuteQuery() {
        stubCriteriaPipeline();
        Training training = new Training();
        when(typedQuery.getResultList()).thenReturn(List.of(training));

        List<Training> result = trainingDao.findByTraineeUsernameAndCriteria(
                "John.Smith",
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 12, 31),
                "Mike Brown",
                "FITNESS"
        );

        assertEquals(1, result.size());
        verify(cb).greaterThanOrEqualTo(any(), eq(LocalDate.of(2026, 1, 1)));
        verify(cb).lessThanOrEqualTo(any(), eq(LocalDate.of(2026, 12, 31)));
        verify(cb).or(any(Predicate.class), any(Predicate.class), any(Predicate.class), any(Predicate.class));
        verify(entityManager).createQuery(cq);
    }

    @Test
    void findByTrainerUsernameAndCriteria_shouldHandleOptionalFiltersAndReturnList() {
        stubCriteriaPipeline();
        Training training = new Training();
        when(typedQuery.getResultList()).thenReturn(List.of(training));

        List<Training> result = trainingDao.findByTrainerUsernameAndCriteria(
                "Mike.Brown",
                LocalDate.of(2026, 2, 1),
                LocalDate.of(2026, 6, 1),
                "John"
        );

        assertEquals(1, result.size());
        verify(cb).greaterThanOrEqualTo(any(), eq(LocalDate.of(2026, 2, 1)));
        verify(cb).lessThanOrEqualTo(any(), eq(LocalDate.of(2026, 6, 1)));
        verify(entityManager).createQuery(cq);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void stubCriteriaPipeline() {
        when(entityManager.getCriteriaBuilder()).thenReturn(cb);
        when(cb.createQuery(Training.class)).thenReturn(cq);
        when(cq.from(Training.class)).thenReturn(root);

        when(root.fetch(anyString())).thenReturn(fetch);
        when(fetch.fetch(anyString())).thenReturn(fetch);

        when(root.join(anyString())).thenReturn(join);
        when(join.join(anyString())).thenReturn(join);

        when(root.get(anyString())).thenReturn((Path) path);
        when(join.get(anyString())).thenReturn((Path) path);

        when(cb.equal(any(Expression.class), any(Object.class))).thenReturn(predicate);
        when(cb.greaterThanOrEqualTo(any(), any(LocalDate.class))).thenReturn(predicate);
        when(cb.lessThanOrEqualTo(any(), any(LocalDate.class))).thenReturn(predicate);
        when(cb.lower(any())).thenReturn(stringExpr);
        when(cb.concat(any(Expression.class), anyString())).thenReturn(stringExpr);
        when(cb.concat(any(Expression.class), any(Expression.class))).thenReturn(stringExpr);
        when(cb.like(any(), anyString())).thenReturn(predicate);
        when(cb.or(any(Predicate.class), any(Predicate.class), any(Predicate.class), any(Predicate.class)))
                .thenReturn(predicate);
        when(cb.asc(any())).thenReturn(order);

        when(cq.select(root)).thenReturn(cq);
        when(cq.where(any(Predicate[].class))).thenReturn(cq);
        when(cq.orderBy(order)).thenReturn(cq);

        when(entityManager.createQuery(cq)).thenReturn(typedQuery);
    }
}
