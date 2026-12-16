package antoniosanp.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

@Schema(description = "Request payload to update a Trainee profile")
public record UpdateTraineeRequest(
        @Schema(description = "Trainee username (immutable, must match path)", example = "John.Smith")
        @NotBlank(message = "Username is required")
        String username,

        @Schema(description = "Updated first name", example = "Johnny")
        @NotBlank(message = "First name is required")
        @Size(max = 100, message = "First name must not exceed 100 characters")
        String firstName,

        @Schema(description = "Updated last name", example = "Smith")
        @NotBlank(message = "Last name is required")
        @Size(max = 100, message = "Last name must not exceed 100 characters")
        String lastName,

        @Schema(description = "Updated date of birth (optional)", example = "1998-05-15")
        @Past(message = "Date of birth must be in the past")
        LocalDate dateOfBirth,

        @Schema(description = "Updated address (optional)", example = "456 Oak Ave")
        @Size(max = 255, message = "Address must not exceed 255 characters")
        String address,

        @Schema(description = "Active flag", example = "true")
        @NotNull(message = "Active status is required")
        Boolean isActive
) {
}
