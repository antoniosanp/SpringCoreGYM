package antoniosanp.client;

import antoniosanp.client.dto.TrainerWorkloadRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
public class TrainerWorkloadClientFallbackFactory implements FallbackFactory<TrainerWorkloadClient> {

    private static final Logger log = LoggerFactory.getLogger(TrainerWorkloadClientFallbackFactory.class);

    @Override
    public TrainerWorkloadClient create(Throwable cause) {
        return (TrainerWorkloadRequest request) -> log.error(
                "Circuit breaker fallback triggered for trainer-workload-service: action={} trainer={} date={} duration={} cause={}",
                request.actionType(),
                request.trainerUsername(),
                request.trainingDate(),
                request.trainingDuration(),
                cause != null ? cause.getMessage() : "unknown"
        );
    }
}
