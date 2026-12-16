package antoniosanp.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

@Schema(description = "Training item returned for a Trainer's trainings list")
public record TrainerTrainingResponse(
        @Schema(description = "Training session name", example = "HIIT Cardio Blast")
        String trainingName,

        @Schema(description = "Training date", example = "2026-06-15")
        LocalDate trainingDate,

        @Schema(description = "Training type name", example = "FITNESS")
        String trainingType,

        @Schema(description = "Training duration in minutes", example = "60")
        Integer trainingDuration,

        @Schema(description = "Trainee full name", example = "John Smith")
        String traineeName
) {
}
