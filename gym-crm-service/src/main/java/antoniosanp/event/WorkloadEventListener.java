package antoniosanp.event;

import antoniosanp.client.TrainerWorkloadClient;
import antoniosanp.client.dto.TrainerWorkloadRequest;
import antoniosanp.exception.GlobalExceptionHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class WorkloadEventListener {

    private static final Logger log = LoggerFactory.getLogger(WorkloadEventListener.class);

    private final TrainerWorkloadClient trainerWorkloadClient;

    public WorkloadEventListener(TrainerWorkloadClient trainerWorkloadClient) {
        this.trainerWorkloadClient = trainerWorkloadClient;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onWorkloadEvent(WorkloadEvent event) {
        String previousTxId = MDC.get(GlobalExceptionHandler.MDC_TRANSACTION_ID);
        boolean txIdApplied = false;
        if (event.transactionId() != null && !event.transactionId().isBlank()) {
            MDC.put(GlobalExceptionHandler.MDC_TRANSACTION_ID, event.transactionId());
            txIdApplied = true;
        }

        TrainerWorkloadRequest request = event.request();
        try {
            log.info("Sending workload update after commit: action={} trainer={} date={} duration={}",
                    request.actionType(), request.trainerUsername(), request.trainingDate(), request.trainingDuration());
            trainerWorkloadClient.updateWorkload(request);
        } finally {
            if (txIdApplied) {
                if (previousTxId != null) {
                    MDC.put(GlobalExceptionHandler.MDC_TRANSACTION_ID, previousTxId);
                } else {
                    MDC.remove(GlobalExceptionHandler.MDC_TRANSACTION_ID);
                }
            }
        }
    }
}
