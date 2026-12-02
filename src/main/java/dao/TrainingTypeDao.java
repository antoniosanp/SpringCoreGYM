package dao;

import domain.TrainingType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class TrainingTypeDao {

    private static final Logger log = LoggerFactory.getLogger(TrainingTypeDao.class);

    private EntityManager entityManager;

    @PersistenceContext
    public void setEntityManager(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public Optional<TrainingType> findById(Long id) {
        log.debug("Finding TrainingType by id={}", id);
        return Optional.ofNullable(entityManager.find(TrainingType.class, id));
    }

    public Optional<TrainingType> findByName(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        log.debug("Finding TrainingType by name={}", name);
        return entityManager.createQuery(
                        "SELECT tt FROM TrainingType tt WHERE LOWER(tt.trainingTypeName) = LOWER(:name)",
                        TrainingType.class)
                .setParameter("name", name.trim())
                .getResultList()
                .stream()
                .findFirst();
    }

    public List<TrainingType> findAll() {
        log.debug("Finding all TrainingTypes");
        return entityManager.createQuery(
                        "SELECT tt FROM TrainingType tt ORDER BY tt.id ASC", TrainingType.class)
                .getResultList();
    }
}
