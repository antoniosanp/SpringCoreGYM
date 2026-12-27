package antoniosanp.workload.dto;

import java.time.Instant;
import java.util.Map;

public record ErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        String transactionId,
        Map<String, String> fieldErrors
) {
}
