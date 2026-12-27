package antoniosanp.monitoring.metrics;

import antoniosanp.repository.TraineeRepository;
import antoniosanp.repository.TrainerRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class GymMetrics {

    public static final String METRIC_LOGIN_ATTEMPTS = "gym.auth.login.attempts";
    public static final String METRIC_PASSWORD_CHANGES = "gym.auth.password.changes";
    public static final String METRIC_USERS_REGISTERED = "gym.users.registered";
    public static final String METRIC_TRAINEES_DELETED = "gym.trainees.deleted";
    public static final String METRIC_TRAININGS_CREATED = "gym.trainings.scheduled";
    public static final String METRIC_TRAINING_CREATION_DURATION = "gym.trainings.creation.duration";
    public static final String METRIC_TRAINING_DURATION_MINUTES = "gym.trainings.duration.minutes";
    public static final String METRIC_ACTIVE_TRAINEES = "gym.trainees.active";
    public static final String METRIC_ACTIVE_TRAINERS = "gym.trainers.active";

    private final MeterRegistry meterRegistry;
    private final Counter loginSuccessCounter;
    private final Counter loginFailureCounter;
    private final Counter passwordChangesCounter;
    private final Counter traineeRegisteredCounter;
    private final Counter trainerRegisteredCounter;
    private final Counter traineesDeletedCounter;
    private final Timer trainingCreationTimer;
    private final DistributionSummary trainingDurationSummary;

    public GymMetrics(
            MeterRegistry meterRegistry,
            TraineeRepository traineeRepository,
            TrainerRepository trainerRepository
    ) {
        this.meterRegistry = meterRegistry;

        this.loginSuccessCounter = Counter.builder(METRIC_LOGIN_ATTEMPTS)
                .description("Total authentication attempts partitioned by outcome")
                .tag("outcome", "success")
                .register(meterRegistry);

        this.loginFailureCounter = Counter.builder(METRIC_LOGIN_ATTEMPTS)
                .description("Total authentication attempts partitioned by outcome")
                .tag("outcome", "failure")
                .register(meterRegistry);

        this.passwordChangesCounter = Counter.builder(METRIC_PASSWORD_CHANGES)
                .description("Total successful password changes")
                .register(meterRegistry);

        this.traineeRegisteredCounter = Counter.builder(METRIC_USERS_REGISTERED)
                .description("Total registered Gym CRM profiles partitioned by role")
                .tag("role", "trainee")
                .register(meterRegistry);

        this.trainerRegisteredCounter = Counter.builder(METRIC_USERS_REGISTERED)
                .description("Total registered Gym CRM profiles partitioned by role")
                .tag("role", "trainer")
                .register(meterRegistry);

        this.traineesDeletedCounter = Counter.builder(METRIC_TRAINEES_DELETED)
                .description("Total hard-deleted Trainee profiles")
                .register(meterRegistry);

        this.trainingCreationTimer = Timer.builder(METRIC_TRAINING_CREATION_DURATION)
                .description("Execution time of training session creation")
                .register(meterRegistry);

        this.trainingDurationSummary = DistributionSummary.builder(METRIC_TRAINING_DURATION_MINUTES)
                .description("Distribution of scheduled training session durations in minutes")
                .baseUnit("minutes")
                .register(meterRegistry);

        Gauge.builder(METRIC_ACTIVE_TRAINEES, traineeRepository, TraineeRepository::countByUserIsActiveTrue)
                .description("Current number of active Trainee profiles")
                .register(meterRegistry);

        Gauge.builder(METRIC_ACTIVE_TRAINERS, trainerRepository, TrainerRepository::countByUserIsActiveTrue)
                .description("Current number of active Trainer profiles")
                .register(meterRegistry);
    }

    public void recordLoginSuccess() {
        loginSuccessCounter.increment();
    }

    public void recordLoginFailure() {
        loginFailureCounter.increment();
    }

    public void recordPasswordChange() {
        passwordChangesCounter.increment();
    }

    public void recordTraineeRegistration() {
        traineeRegisteredCounter.increment();
    }

    public void recordTrainerRegistration() {
        trainerRegisteredCounter.increment();
    }

    public void recordTraineeDeletion() {
        traineesDeletedCounter.increment();
    }

    public Timer.Sample startTimer() {
        return Timer.start(meterRegistry);
    }

    public void recordTrainingCreated(String trainingTypeName, int durationMinutes, Timer.Sample sample) {
        String normalizedType = (trainingTypeName != null && !trainingTypeName.isBlank())
                ? trainingTypeName.trim().toUpperCase(Locale.ROOT)
                : "UNKNOWN";

        Counter.builder(METRIC_TRAININGS_CREATED)
                .description("Total created training sessions partitioned by training type")
                .tag("type", normalizedType)
                .register(meterRegistry)
                .increment();

        trainingDurationSummary.record(durationMinutes);
        if (sample != null) {
            sample.stop(trainingCreationTimer);
        }
    }
}
