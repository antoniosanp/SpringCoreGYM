package antoniosanp.client;

import antoniosanp.client.dto.TrainerWorkloadRequest;
import antoniosanp.client.dto.WorkloadActionType;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

class TrainerWorkloadClientFallbackFactoryTest {

    private final TrainerWorkloadClientFallbackFactory factory = new TrainerWorkloadClientFallbackFactory();

    @Test
    void create_returnsFailOpenFallback() {
        TrainerWorkloadRequest request = new TrainerWorkloadRequest(
                "John.Doe", "John", "Doe", true,
                LocalDate.of(2026, 3, 15), 60, WorkloadActionType.ADD
        );

        TrainerWorkloadClient fallback = factory.create(new RuntimeException("Service unavailable"));

        assertDoesNotThrow(() -> fallback.updateWorkload(request));
    }
}
