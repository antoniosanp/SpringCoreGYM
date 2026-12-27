package antoniosanp.monitoring.health;

import antoniosanp.repository.TraineeRepository;
import antoniosanp.repository.TrainerRepository;
import antoniosanp.repository.TrainingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

@Component("gymDomain")
public class GymDomainHealthIndicator implements HealthIndicator {

    private static final Logger log = LoggerFactory.getLogger(GymDomainHealthIndicator.class);

    private final TraineeRepository traineeRepository;
    private final TrainerRepository trainerRepository;
    private final TrainingRepository trainingRepository;

    public GymDomainHealthIndicator(
            TraineeRepository traineeRepository,
            TrainerRepository trainerRepository,
            TrainingRepository trainingRepository
    ) {
        this.traineeRepository = traineeRepository;
        this.trainerRepository = trainerRepository;
        this.trainingRepository = trainingRepository;
    }

    @Override
    public Health health() {
        try {
            long totalTrainees = traineeRepository.count();
            long activeTrainees = traineeRepository.countByUserIsActiveTrue();
            long totalTrainers = trainerRepository.count();
            long activeTrainers = trainerRepository.countByUserIsActiveTrue();
            long totalTrainings = trainingRepository.count();

            return Health.up()
                    .withDetail("totalTrainees", totalTrainees)
                    .withDetail("activeTrainees", activeTrainees)
                    .withDetail("totalTrainers", totalTrainers)
                    .withDetail("activeTrainers", activeTrainers)
                    .withDetail("totalTrainings", totalTrainings)
                    .build();
        } catch (Exception ex) {
            log.error("Gym domain health check failed while querying repositories", ex);
            return Health.down(ex).build();
        }
    }
}
