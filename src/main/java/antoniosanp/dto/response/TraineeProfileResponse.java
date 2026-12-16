package antoniosanp.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.List;

@Schema(description = "Trainee profile details")
public record TraineeProfileResponse(
        @Schema(description = "Trainee first name", example = "John")
        String firstName,

        @Schema(description = "Trainee last name", example = "Smith")
        String lastName,

        @Schema(description = "Date of birth", example = "1998-05-15")
        LocalDate dateOfBirth,

        @Schema(description = "Address", example = "123 Main St")
        String address,

        @Schema(description = "Active flag", example = "true")
        Boolean isActive,

        @Schema(description = "Assigned trainers list")
        List<TrainerSummaryResponse> trainers
) {
}
