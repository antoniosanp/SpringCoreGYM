package antoniosanp.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

@Schema(description = "Request payload to replace a Trainee's assigned trainers list")
public record UpdateTraineeTrainersRequest(
        @Schema(description = "Trainee username (optional if provided in path; if present, must match path)", example = "John.Smith")
        String traineeUsername,

        @Schema(description = "Complete list of trainer usernames to assign", example = "[\"Michael.Brown\", \"Sara.Lee\"]")
        @NotNull(message = "Trainers list is required")
        List<@NotBlank(message = "Trainer username cannot be blank") String> trainerUsernames
) {
}
