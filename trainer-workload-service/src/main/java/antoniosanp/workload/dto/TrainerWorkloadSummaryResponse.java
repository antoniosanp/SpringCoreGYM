package antoniosanp.workload.dto;

import java.util.List;

public record TrainerWorkloadSummaryResponse(
        String trainerUsername,
        String trainerFirstName,
        String trainerLastName,
        Boolean trainerStatus,
        List<YearSummaryResponse> years
) {
}
