package antoniosanp.workload.repository;

import antoniosanp.workload.domain.TrainerWorkloadEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TrainerWorkloadRepository extends JpaRepository<TrainerWorkloadEntity, Long> {

    Optional<TrainerWorkloadEntity> findByUsername(String username);
}
