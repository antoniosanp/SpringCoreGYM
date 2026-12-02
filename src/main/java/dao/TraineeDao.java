package dao;

import domain.Trainee;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class TraineeDao {

    private static final Logger log = LoggerFactory.getLogger(TraineeDao.class);

    private EntityManager entityManager;

    @PersistenceContext
    public void setEntityManager(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public Trainee save(Trainee trainee) {
        if (trainee == null) {
            throw new IllegalArgumentException("Trainee cannot be null");
        }
        if (trainee.getId() == null) {
            entityManager.persist(trainee);
            log.debug("Persisted new trainee with id={}", trainee.getId());
            return trainee;
        }
        Trainee merged = entityManager.merge(trainee);
        log.debug("Merged trainee with id={}", merged.getId());
        return merged;
    }

    public Optional<Trainee> findById(Long id) {
        log.debug("Finding trainee by id={}", id);
        return Optional.ofNullable(entityManager.find(Trainee.class, id));
    }

    public Optional<Trainee> findByUsername(String username) {
        log.debug("Finding trainee by username={}", username);
        return entityManager.createQuery(
                        "SELECT DISTINCT t FROM Trainee t " +
                                "JOIN FETCH t.user " +
                                "LEFT JOIN FETCH t.trainers tr " +
                                "LEFT JOIN FETCH tr.user " +
                                "LEFT JOIN FETCH tr.specialization " +
                                "WHERE t.user.username = :username",
                        Trainee.class)
                .setParameter("username", username)
                .getResultList()
                .stream()
                .findFirst();
    }

    public void delete(Trainee trainee) {
        if (trainee == null) {
            throw new IllegalArgumentException("Trainee cannot be null");
        }
        Trainee managed = entityManager.contains(trainee) ? trainee : entityManager.merge(trainee);
        entityManager.remove(managed);
        log.debug("Removed trainee with id={}", managed.getId());
    }
}
