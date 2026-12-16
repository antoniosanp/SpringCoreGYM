package repository;

import domain.TrainingType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TrainingTypeRepository extends JpaRepository<TrainingType, Long> {

    Optional<TrainingType> findByTrainingTypeNameIgnoreCase(String trainingTypeName);

    List<TrainingType> findAllByOrderByIdAsc();
}
