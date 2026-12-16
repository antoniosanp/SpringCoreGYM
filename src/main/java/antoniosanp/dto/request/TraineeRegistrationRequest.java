package antoniosanp.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

@Schema(description = "Request payload to register a new Trainee profile")
public record TraineeRegistrationRequest(
        @Schema(description = "Trainee first name", example = "John")
        @NotBlank(message = "First name is required")
        @Size(max = 100, message = "First name must not exceed 100 characters")
        String firstName,

        @Schema(description = "Trainee last name", example = "Smith")
        @NotBlank(message = "Last name is required")
        @Size(max = 100, message = "Last name must not exceed 100 characters")
        String lastName,

        @Schema(description = "Trainee date of birth (optional, ISO format YYYY-MM-DD)", example = "1998-05-15")
        @Past(message = "Date of birth must be in the past")
        LocalDate dateOfBirth,

        @Schema(description = "Trainee street address (optional)", example = "123 Main St")
        @Size(max = 255, message = "Address must not exceed 255 characters")
        String address
) {
}
