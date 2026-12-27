package antoniosanp.event;

import antoniosanp.client.TrainerWorkloadClient;
import antoniosanp.client.dto.TrainerWorkloadRequest;
import antoniosanp.client.dto.WorkloadActionType;
import antoniosanp.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;

import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class WorkloadEventListenerTest {

    @Mock
    private TrainerWorkloadClient trainerWorkloadClient;

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    void onWorkloadEvent_propagatesTransactionIdAndRestoresMdc() {
        WorkloadEventListener listener = new WorkloadEventListener(trainerWorkloadClient);
        TrainerWorkloadRequest request = new TrainerWorkloadRequest(
                "John.Doe", "John", "Doe", true,
                LocalDate.of(2026, 3, 15), 60, WorkloadActionType.ADD
        );
        AtomicReference<String> seenTxId = new AtomicReference<>();
        doAnswer(inv -> {
            seenTxId.set(MDC.get(GlobalExceptionHandler.MDC_TRANSACTION_ID));
            return null;
        }).when(trainerWorkloadClient).updateWorkload(any());

        listener.onWorkloadEvent(new WorkloadEvent(request, "tx-event-1"));

        verify(trainerWorkloadClient).updateWorkload(request);
        assertEquals("tx-event-1", seenTxId.get());
        assertNull(MDC.get(GlobalExceptionHandler.MDC_TRANSACTION_ID));
    }
}
