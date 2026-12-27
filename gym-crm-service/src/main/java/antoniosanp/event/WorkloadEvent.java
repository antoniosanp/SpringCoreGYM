package antoniosanp.event;

import antoniosanp.client.dto.TrainerWorkloadRequest;

public record WorkloadEvent(
        TrainerWorkloadRequest request,
        String transactionId
) {
}
