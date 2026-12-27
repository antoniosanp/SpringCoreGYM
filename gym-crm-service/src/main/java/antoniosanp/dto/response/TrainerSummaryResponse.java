package antoniosanp.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Summary information of a Trainer")
public record TrainerSummaryResponse(
        @Schema(description = "Trainer username", example = "Michael.Brown")
        String username,

        @Schema(description = "Trainer first name", example = "Michael")
        String firstName,

        @Schema(description = "Trainer last name", example = "Brown")
        String lastName,

        @Schema(description = "Trainer specialization name", example = "FITNESS")
        String specialization
) {
}
