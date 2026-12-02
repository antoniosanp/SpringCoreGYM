package dao;

import domain.Trainee;
import domain.Trainer;
import domain.Training;
import domain.TrainingType;
import domain.User;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class TrainingDao {

    private static final Logger log = LoggerFactory.getLogger(TrainingDao.class);

    private EntityManager entityManager;

    @PersistenceContext
    public void setEntityManager(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public Training save(Training training) {
        if (training == null) {
            throw new IllegalArgumentException("Training cannot be null");
        }
        if (training.getId() == null) {
            entityManager.persist(training);
            log.debug("Persisted new training with id={}", training.getId());
            return training;
        }
        Training merged = entityManager.merge(training);
        log.debug("Merged training with id={}", merged.getId());
        return merged;
    }

    public Optional<Training> findById(Long id) {
        log.debug("Finding training by id={}", id);
        return Optional.ofNullable(entityManager.find(Training.class, id));
    }

    public List<Training> findByTraineeUsernameAndCriteria(
            String traineeUsername,
            LocalDate fromDate,
            LocalDate toDate,
            String trainerName,
            String trainingTypeName
    ) {
        log.debug("Querying trainings for trainee={}, fromDate={}, toDate={}, trainerName={}, trainingType={}",
                traineeUsername, fromDate, toDate, trainerName, trainingTypeName);

        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Training> cq = cb.createQuery(Training.class);
        Root<Training> training = cq.from(Training.class);

        training.fetch("trainee").fetch("user");
        training.fetch("trainer").fetch("user");
        training.fetch("trainingType");

        Join<Training, Trainee> traineeJoin = training.join("trainee");
        Join<Trainee, User> traineeUserJoin = traineeJoin.join("user");
        Join<Training, Trainer> trainerJoin = training.join("trainer");
        Join<Trainer, User> trainerUserJoin = trainerJoin.join("user");
        Join<Training, TrainingType> typeJoin = training.join("trainingType");

        List<Predicate> predicates = new ArrayList<>();
        predicates.add(cb.equal(traineeUserJoin.<String>get("username"), traineeUsername));

        if (fromDate != null) {
            predicates.add(cb.greaterThanOrEqualTo(training.<LocalDate>get("trainingDate"), fromDate));
        }
        if (toDate != null) {
            predicates.add(cb.lessThanOrEqualTo(training.<LocalDate>get("trainingDate"), toDate));
        }
        if (trainerName != null && !trainerName.isBlank()) {
            predicates.add(buildUserNameMatchPredicate(cb, trainerUserJoin, trainerName));
        }
        if (trainingTypeName != null && !trainingTypeName.isBlank()) {
            predicates.add(cb.equal(
                    cb.lower(typeJoin.<String>get("trainingTypeName")),
                    trainingTypeName.trim().toLowerCase()
            ));
        }

        cq.select(training)
                .where(predicates.toArray(new Predicate[0]))
                .orderBy(cb.asc(training.get("trainingDate")));

        return entityManager.createQuery(cq).getResultList();
    }

    public List<Training> findByTrainerUsernameAndCriteria(
            String trainerUsername,
            LocalDate fromDate,
            LocalDate toDate,
            String traineeName
    ) {
        log.debug("Querying trainings for trainer={}, fromDate={}, toDate={}, traineeName={}",
                trainerUsername, fromDate, toDate, traineeName);

        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Training> cq = cb.createQuery(Training.class);
        Root<Training> training = cq.from(Training.class);

        training.fetch("trainee").fetch("user");
        training.fetch("trainer").fetch("user");
        training.fetch("trainingType");

        Join<Training, Trainer> trainerJoin = training.join("trainer");
        Join<Trainer, User> trainerUserJoin = trainerJoin.join("user");
        Join<Training, Trainee> traineeJoin = training.join("trainee");
        Join<Trainee, User> traineeUserJoin = traineeJoin.join("user");

        List<Predicate> predicates = new ArrayList<>();
        predicates.add(cb.equal(trainerUserJoin.<String>get("username"), trainerUsername));

        if (fromDate != null) {
            predicates.add(cb.greaterThanOrEqualTo(training.<LocalDate>get("trainingDate"), fromDate));
        }
        if (toDate != null) {
            predicates.add(cb.lessThanOrEqualTo(training.<LocalDate>get("trainingDate"), toDate));
        }
        if (traineeName != null && !traineeName.isBlank()) {
            predicates.add(buildUserNameMatchPredicate(cb, traineeUserJoin, traineeName));
        }

        cq.select(training)
                .where(predicates.toArray(new Predicate[0]))
                .orderBy(cb.asc(training.get("trainingDate")));

        return entityManager.createQuery(cq).getResultList();
    }

    private Predicate buildUserNameMatchPredicate(CriteriaBuilder cb, Join<?, User> userJoin, String nameQuery) {
        String pattern = "%" + nameQuery.trim().toLowerCase() + "%";
        Predicate matchUsername = cb.like(cb.lower(userJoin.<String>get("username")), pattern);
        Predicate matchFirstName = cb.like(cb.lower(userJoin.<String>get("firstName")), pattern);
        Predicate matchLastName = cb.like(cb.lower(userJoin.<String>get("lastName")), pattern);
        Predicate matchFullName = cb.like(
                cb.lower(cb.concat(cb.concat(userJoin.<String>get("firstName"), " "), userJoin.<String>get("lastName"))),
                pattern
        );
        return cb.or(matchUsername, matchFirstName, matchLastName, matchFullName);
    }
}
