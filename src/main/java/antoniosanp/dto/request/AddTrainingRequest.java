package antoniosanp.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

@Schema(description = "Request payload to add a new Training session (training type is derived from the trainer's specialization)")
public record AddTrainingRequest(
        @Schema(description = "Trainee username", example = "John.Smith")
        @NotBlank(message = "Trainee username is required")
        String traineeUsername,

        @Schema(description = "Trainer username", example = "Michael.Brown")
        @NotBlank(message = "Trainer username is required")
        String trainerUsername,

        @Schema(description = "Training session name", example = "HIIT Cardio Blast")
        @NotBlank(message = "Training name is required")
        @Size(max = 150, message = "Training name must not exceed 150 characters")
        String trainingName,

        @Schema(description = "Training date (ISO format YYYY-MM-DD)", example = "2026-06-15")
        @NotNull(message = "Training date is required")
        LocalDate trainingDate,

        @Schema(description = "Training duration in minutes (must be positive)", example = "60")
        @NotNull(message = "Training duration is required")
        @Positive(message = "Training duration must be positive")
        Integer trainingDuration
) {
}
