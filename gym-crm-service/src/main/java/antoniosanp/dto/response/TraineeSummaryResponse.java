package antoniosanp.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Summary information of a Trainee")
public record TraineeSummaryResponse(
        @Schema(description = "Trainee username", example = "John.Smith")
        String username,

        @Schema(description = "Trainee first name", example = "John")
        String firstName,

        @Schema(description = "Trainee last name", example = "Smith")
        String lastName
) {
}
