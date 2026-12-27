package antoniosanp.monitoring.metrics;

import antoniosanp.repository.TraineeRepository;
import antoniosanp.repository.TrainerRepository;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GymMetricsTest {

    @Mock
    private TraineeRepository traineeRepository;

    @Mock
    private TrainerRepository trainerRepository;

    private SimpleMeterRegistry registry;
    private GymMetrics gymMetrics;

    @BeforeEach
    void setUp() {
        registry = new SimpleMeterRegistry();
        gymMetrics = new GymMetrics(registry, traineeRepository, trainerRepository);
    }

    @Test
    void countersTimersSummariesAndLiveGauges_shouldRecordAllBusinessEvents() {
        gymMetrics.recordLoginSuccess();
        gymMetrics.recordLoginSuccess();
        gymMetrics.recordLoginFailure();
        gymMetrics.recordPasswordChange();

        gymMetrics.recordTraineeRegistration();
        gymMetrics.recordTraineeRegistration();
        gymMetrics.recordTrainerRegistration();
        gymMetrics.recordTraineeDeletion();

        Timer.Sample sample1 = gymMetrics.startTimer();
        gymMetrics.recordTrainingCreated("fitness", 45, sample1);

        Timer.Sample sample2 = gymMetrics.startTimer();
        gymMetrics.recordTrainingCreated("YOGA", 60, sample2);
        gymMetrics.recordTrainingCreated(" ", 30, null);

        assertEquals(2.0, registry.get(GymMetrics.METRIC_LOGIN_ATTEMPTS).tag("outcome", "success").counter().count());
        assertEquals(1.0, registry.get(GymMetrics.METRIC_LOGIN_ATTEMPTS).tag("outcome", "failure").counter().count());
        assertEquals(1.0, registry.get(GymMetrics.METRIC_PASSWORD_CHANGES).counter().count());

        assertEquals(2.0, registry.get(GymMetrics.METRIC_USERS_REGISTERED).tag("role", "trainee").counter().count());
        assertEquals(1.0, registry.get(GymMetrics.METRIC_USERS_REGISTERED).tag("role", "trainer").counter().count());
        assertEquals(1.0, registry.get(GymMetrics.METRIC_TRAINEES_DELETED).counter().count());

        assertEquals(1.0, registry.get(GymMetrics.METRIC_TRAININGS_CREATED).tag("type", "FITNESS").counter().count());
        assertEquals(1.0, registry.get(GymMetrics.METRIC_TRAININGS_CREATED).tag("type", "YOGA").counter().count());
        assertEquals(1.0, registry.get(GymMetrics.METRIC_TRAININGS_CREATED).tag("type", "UNKNOWN").counter().count());

        Timer timer = registry.get(GymMetrics.METRIC_TRAINING_CREATION_DURATION).timer();
        assertEquals(2L, timer.count());

        DistributionSummary summary = registry.get(GymMetrics.METRIC_TRAINING_DURATION_MINUTES).summary();
        assertEquals(3L, summary.count());
        assertEquals(135.0, summary.totalAmount());

        when(traineeRepository.countByUserIsActiveTrue()).thenReturn(7L);
        when(trainerRepository.countByUserIsActiveTrue()).thenReturn(4L);

        assertEquals(7.0, registry.get(GymMetrics.METRIC_ACTIVE_TRAINEES).gauge().value());
        assertEquals(4.0, registry.get(GymMetrics.METRIC_ACTIVE_TRAINERS).gauge().value());
        assertTrue(timer.totalTime(java.util.concurrent.TimeUnit.NANOSECONDS) >= 0);
    }
}
