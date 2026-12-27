package antoniosanp.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Constant Training Type item")
public record TrainingTypeResponse(
        @Schema(description = "Training type ID", example = "1")
        Long trainingTypeId,

        @Schema(description = "Training type name", example = "FITNESS")
        String trainingType
) {
}
