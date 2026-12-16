package antoniosanp.monitoring.health;

import antoniosanp.domain.TrainingType;
import antoniosanp.repository.TrainingTypeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Component("trainingTypeCatalog")
public class TrainingTypeCatalogHealthIndicator implements HealthIndicator {

    private static final Logger log = LoggerFactory.getLogger(TrainingTypeCatalogHealthIndicator.class);

    public static final List<String> REQUIRED_TYPES = List.of(
            "FITNESS", "YOGA", "ZUMBA", "STRETCHING", "RESISTANCE"
    );

    private final TrainingTypeRepository trainingTypeRepository;

    public TrainingTypeCatalogHealthIndicator(TrainingTypeRepository trainingTypeRepository) {
        this.trainingTypeRepository = trainingTypeRepository;
    }

    @Override
    public Health health() {
        try {
            List<String> presentTypes = trainingTypeRepository.findAllByOrderByIdAsc().stream()
                    .map(TrainingType::getTrainingTypeName)
                    .toList();

            Set<String> normalizedPresent = presentTypes.stream()
                    .map(name -> name.toUpperCase(Locale.ROOT))
                    .collect(Collectors.toSet());

            List<String> missingTypes = REQUIRED_TYPES.stream()
                    .filter(req -> !normalizedPresent.contains(req))
                    .toList();

            if (!missingTypes.isEmpty()) {
                log.warn("TrainingType catalog health check DOWN: missing required types={}", missingTypes);
                return Health.down()
                        .withDetail("catalogSize", presentTypes.size())
                        .withDetail("presentTypes", presentTypes)
                        .withDetail("missingTypes", missingTypes)
                        .build();
            }

            return Health.up()
                    .withDetail("catalogSize", presentTypes.size())
                    .withDetail("types", presentTypes)
                    .build();
        } catch (Exception ex) {
            log.error("TrainingType catalog health check failed due to database error", ex);
            return Health.down(ex).build();
        }
    }
}
