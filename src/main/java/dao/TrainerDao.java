package dao;

import domain.Trainer;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public class TrainerDao {

    private static final Logger log = LoggerFactory.getLogger(TrainerDao.class);

    private EntityManager entityManager;

    @PersistenceContext
    public void setEntityManager(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public Trainer save(Trainer trainer) {
        if (trainer == null) {
            throw new IllegalArgumentException("Trainer cannot be null");
        }
        if (trainer.getId() == null) {
            entityManager.persist(trainer);
            log.debug("Persisted new trainer with id={}", trainer.getId());
            return trainer;
        }
        Trainer merged = entityManager.merge(trainer);
        log.debug("Merged trainer with id={}", merged.getId());
        return merged;
    }

    public Optional<Trainer> findById(Long id) {
        log.debug("Finding trainer by id={}", id);
        return Optional.ofNullable(entityManager.find(Trainer.class, id));
    }

    public Optional<Trainer> findByUsername(String username) {
        log.debug("Finding trainer by username={}", username);
        return entityManager.createQuery(
                        "SELECT DISTINCT t FROM Trainer t " +
                                "JOIN FETCH t.user " +
                                "JOIN FETCH t.specialization " +
                                "LEFT JOIN FETCH t.trainees tn " +
                                "LEFT JOIN FETCH tn.user " +
                                "WHERE t.user.username = :username",
                        Trainer.class)
                .setParameter("username", username)
                .getResultList()
                .stream()
                .findFirst();
    }

    public List<Trainer> findByUsernames(Collection<String> usernames) {
        if (usernames == null || usernames.isEmpty()) {
            return List.of();
        }
        log.debug("Finding trainers by usernames count={}", usernames.size());
        return entityManager.createQuery(
                        "SELECT DISTINCT t FROM Trainer t " +
                                "JOIN FETCH t.user " +
                                "JOIN FETCH t.specialization " +
                                "WHERE t.user.username IN :usernames",
                        Trainer.class)
                .setParameter("usernames", usernames)
                .getResultList();
    }

    public List<Trainer> findUnassignedByTraineeUsername(String traineeUsername) {
        log.debug("Finding active trainers not assigned to trainee username={}", traineeUsername);
        return entityManager.createQuery(
                        "SELECT tr FROM Trainer tr " +
                                "JOIN FETCH tr.user u " +
                                "JOIN FETCH tr.specialization " +
                                "WHERE u.isActive = true " +
                                "AND NOT EXISTS (" +
                                "    SELECT 1 FROM Trainee tn " +
                                "    JOIN tn.trainers assigned " +
                                "    WHERE tn.user.username = :traineeUsername " +
                                "    AND assigned.id = tr.id" +
                                ") " +
                                "ORDER BY tr.id ASC",
                        Trainer.class)
                .setParameter("traineeUsername", traineeUsername)
                .getResultList();
    }
}
