package antoniosanp.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.List;

@Schema(description = "Updated Trainee profile details")
public record UpdateTraineeResponse(
        @Schema(description = "Trainee username", example = "John.Smith")
        String username,

        @Schema(description = "Trainee first name", example = "Johnny")
        String firstName,

        @Schema(description = "Trainee last name", example = "Smith")
        String lastName,

        @Schema(description = "Date of birth", example = "1998-05-15")
        LocalDate dateOfBirth,

        @Schema(description = "Address", example = "456 Oak Ave")
        String address,

        @Schema(description = "Active flag", example = "true")
        Boolean isActive,

        @Schema(description = "Assigned trainers list")
        List<TrainerSummaryResponse> trainers
) {
}
