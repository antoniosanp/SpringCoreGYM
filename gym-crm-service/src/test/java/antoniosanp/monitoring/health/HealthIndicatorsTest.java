package antoniosanp.monitoring.health;

import antoniosanp.domain.TrainingType;
import antoniosanp.repository.TraineeRepository;
import antoniosanp.repository.TrainerRepository;
import antoniosanp.repository.TrainingRepository;
import antoniosanp.repository.TrainingTypeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HealthIndicatorsTest {

    @Mock
    private TrainingTypeRepository trainingTypeRepository;

    @Mock
    private TraineeRepository traineeRepository;

    @Mock
    private TrainerRepository trainerRepository;

    @Mock
    private TrainingRepository trainingRepository;

    @Test
    void trainingTypeCatalogHealthIndicator_shouldReportUpWhenAllRequiredTypesExistAndDownOtherwise() {
        TrainingTypeCatalogHealthIndicator indicator = new TrainingTypeCatalogHealthIndicator(trainingTypeRepository);

        when(trainingTypeRepository.findAllByOrderByIdAsc()).thenReturn(List.of(
                new TrainingType(1L, "FITNESS"),
                new TrainingType(2L, "YOGA"),
                new TrainingType(3L, "ZUMBA"),
                new TrainingType(4L, "STRETCHING"),
                new TrainingType(5L, "RESISTANCE")
        ));

        Health upHealth = indicator.health();
        assertEquals(Status.UP, upHealth.getStatus());
        assertEquals(5, upHealth.getDetails().get("catalogSize"));

        when(trainingTypeRepository.findAllByOrderByIdAsc()).thenReturn(List.of(
                new TrainingType(1L, "FITNESS"),
                new TrainingType(2L, "YOGA")
        ));

        Health incompleteHealth = indicator.health();
        assertEquals(Status.DOWN, incompleteHealth.getStatus());
        assertEquals(List.of("ZUMBA", "STRETCHING", "RESISTANCE"), incompleteHealth.getDetails().get("missingTypes"));

        when(trainingTypeRepository.findAllByOrderByIdAsc()).thenThrow(new RuntimeException("DB unreachable"));
        assertEquals(Status.DOWN, indicator.health().getStatus());
    }

    @Test
    void gymDomainHealthIndicator_shouldReportOperationalCountsAndDownOnFailure() {
        GymDomainHealthIndicator indicator = new GymDomainHealthIndicator(
                traineeRepository, trainerRepository, trainingRepository
        );

        when(traineeRepository.count()).thenReturn(10L);
        when(traineeRepository.countByUserIsActiveTrue()).thenReturn(8L);
        when(trainerRepository.count()).thenReturn(4L);
        when(trainerRepository.countByUserIsActiveTrue()).thenReturn(3L);
        when(trainingRepository.count()).thenReturn(25L);

        Health health = indicator.health();
        assertEquals(Status.UP, health.getStatus());
        assertEquals(10L, health.getDetails().get("totalTrainees"));
        assertEquals(8L, health.getDetails().get("activeTrainees"));
        assertEquals(4L, health.getDetails().get("totalTrainers"));
        assertEquals(3L, health.getDetails().get("activeTrainers"));
        assertEquals(25L, health.getDetails().get("totalTrainings"));

        when(traineeRepository.count()).thenThrow(new RuntimeException("Connection lost"));
        assertEquals(Status.DOWN, indicator.health().getStatus());
    }

    @Test
    void jvmMemoryHealthIndicator_shouldReportUpBelowThresholdAndDownAboveThreshold() {
        JvmMemoryHealthIndicator healthyIndicator = new JvmMemoryHealthIndicator(
                90.0,
                () -> new JvmMemoryHealthIndicator.MemorySnapshot(450_000_000L, 1_000_000_000L)
        );

        Health up = healthyIndicator.health();
        assertEquals(Status.UP, up.getStatus());
        assertEquals(45.0, up.getDetails().get("usagePercent"));

        JvmMemoryHealthIndicator overloadedIndicator = new JvmMemoryHealthIndicator(
                90.0,
                () -> new JvmMemoryHealthIndicator.MemorySnapshot(950_000_000L, 1_000_000_000L)
        );

        Health down = overloadedIndicator.health();
        assertEquals(Status.DOWN, down.getStatus());
        assertEquals(95.0, down.getDetails().get("usagePercent"));
    }
}
