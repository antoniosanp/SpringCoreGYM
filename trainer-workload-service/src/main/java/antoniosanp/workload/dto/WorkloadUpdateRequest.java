package antoniosanp.workload.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;

public record WorkloadUpdateRequest(
        @NotBlank(message = "trainerUsername is required")
        String trainerUsername,

        @NotBlank(message = "trainerFirstName is required")
        String trainerFirstName,

        @NotBlank(message = "trainerLastName is required")
        String trainerLastName,

        @NotNull(message = "isActive is required")
        Boolean isActive,

        @NotNull(message = "trainingDate is required")
        LocalDate trainingDate,

        @NotNull(message = "trainingDuration is required")
        @Positive(message = "trainingDuration must be positive")
        Integer trainingDuration,

        @NotNull(message = "actionType is required")
        ActionType actionType
) {
}
