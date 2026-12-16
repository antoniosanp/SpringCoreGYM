package antoniosanp.repository;

import antoniosanp.domain.Trainee;
import antoniosanp.domain.Trainer;
import antoniosanp.domain.Training;
import antoniosanp.domain.TrainingType;
import antoniosanp.domain.User;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public final class TrainingSpecifications {

    private TrainingSpecifications() {
    }

    public static Specification<Training> forTrainee(
            String traineeUsername,
            LocalDate fromDate,
            LocalDate toDate,
            String trainerName,
            String trainingTypeName
    ) {
        return (root, query, cb) -> {
            if (query != null && query.getResultType() != Long.class && query.getResultType() != long.class) {
                root.fetch("trainee").fetch("user");
                root.fetch("trainer").fetch("user");
                root.fetch("trainingType");
                query.distinct(true);
            }

            Join<Training, Trainee> traineeJoin = root.join("trainee");
            Join<Trainee, User> traineeUserJoin = traineeJoin.join("user");
            Join<Training, Trainer> trainerJoin = root.join("trainer");
            Join<Trainer, User> trainerUserJoin = trainerJoin.join("user");
            Join<Training, TrainingType> typeJoin = root.join("trainingType");

            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(traineeUserJoin.<String>get("username"), traineeUsername));

            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.<LocalDate>get("trainingDate"), fromDate));
            }
            if (toDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.<LocalDate>get("trainingDate"), toDate));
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

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    public static Specification<Training> forTrainer(
            String trainerUsername,
            LocalDate fromDate,
            LocalDate toDate,
            String traineeName
    ) {
        return (root, query, cb) -> {
            if (query != null && query.getResultType() != Long.class && query.getResultType() != long.class) {
                root.fetch("trainee").fetch("user");
                root.fetch("trainer").fetch("user");
                root.fetch("trainingType");
                query.distinct(true);
            }

            Join<Training, Trainer> trainerJoin = root.join("trainer");
            Join<Trainer, User> trainerUserJoin = trainerJoin.join("user");
            Join<Training, Trainee> traineeJoin = root.join("trainee");
            Join<Trainee, User> traineeUserJoin = traineeJoin.join("user");

            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(trainerUserJoin.<String>get("username"), trainerUsername));

            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.<LocalDate>get("trainingDate"), fromDate));
            }
            if (toDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.<LocalDate>get("trainingDate"), toDate));
            }
            if (traineeName != null && !traineeName.isBlank()) {
                predicates.add(buildUserNameMatchPredicate(cb, traineeUserJoin, traineeName));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static Predicate buildUserNameMatchPredicate(CriteriaBuilder cb, Join<?, User> userJoin, String nameQuery) {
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
