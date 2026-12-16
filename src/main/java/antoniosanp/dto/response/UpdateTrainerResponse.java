package antoniosanp.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Updated Trainer profile details")
public record UpdateTrainerResponse(
        @Schema(description = "Trainer username", example = "Michael.Brown")
        String username,

        @Schema(description = "Trainer first name", example = "Mike")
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
