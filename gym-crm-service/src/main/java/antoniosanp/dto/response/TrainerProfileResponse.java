package antoniosanp.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Trainer profile details")
public record TrainerProfileResponse(
        @Schema(description = "Trainer first name", example = "Michael")
        String firstName,

        @Schema(description = "Trainer last name", example = "Brown")
        String lastName,

        @Schema(description = "Specialization name", example = "FITNESS")
        String specialization,

        @Schema(description = "Active flag", example = "true")
        Boolean isActive,

        @Schema(description = "Assigned trainees list")
        List<TraineeSummaryResponse> trainees
) {
}
