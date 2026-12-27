package antoniosanp.workload.controller;

import antoniosanp.workload.config.OpenApiConfig;
import antoniosanp.workload.dto.ErrorResponse;
import antoniosanp.workload.dto.TrainerWorkloadSummaryResponse;
import antoniosanp.workload.dto.WorkloadUpdateRequest;
import antoniosanp.workload.service.WorkloadService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/workloads")
@Validated
@Tag(name = "Workloads", description = "Trainer monthly workload tracking and summary queries")
public class WorkloadController {

    private final WorkloadService workloadService;

    public WorkloadController(WorkloadService workloadService) {
        this.workloadService = workloadService;
    }

    @Operation(
            summary = "Update Trainer Workload",
            description = "Adds or subtracts training duration for a trainer in the corresponding year and month",
            security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Workload updated"),
            @ApiResponse(responseCode = "400", description = "Validation error",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Missing or invalid Bearer JWT",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Requires ROLE_SERVICE",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping
    public ResponseEntity<Void> updateWorkload(@Valid @RequestBody WorkloadUpdateRequest request) {
        workloadService.updateWorkload(request);
        return ResponseEntity.ok().build();
    }

    @Operation(
            summary = "Get Trainer Workload Summary",
            description = "Returns the trainer's monthly summary grouped by year and month, optionally filtered by year and month",
            security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Workload summary retrieved"),
            @ApiResponse(responseCode = "400", description = "Invalid filter parameter",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Missing or invalid Bearer JWT",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Requires ROLE_SERVICE or owning ROLE_TRAINER",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Trainer workload not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/{username}")
    public ResponseEntity<TrainerWorkloadSummaryResponse> getSummary(
            @PathVariable("username") String username,
            @Parameter(description = "Optional year filter", example = "2026")
            @RequestParam(name = "year", required = false) Integer year,
            @Parameter(description = "Optional month filter (1-12)", example = "3")
            @RequestParam(name = "month", required = false) @Min(1) @Max(12) Integer month,
            @Parameter(hidden = true) Authentication authentication
    ) {
        verifyAccess(authentication, username);
        return ResponseEntity.ok(workloadService.getSummary(username, year, month));
    }

    private void verifyAccess(Authentication authentication, String targetUsername) {
        if (authentication == null) {
            throw new AccessDeniedException("Access denied");
        }
        boolean isService = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SERVICE".equals(a.getAuthority()));
        if (!isService && !targetUsername.equals(authentication.getName())) {
            throw new AccessDeniedException("Trainers can only access their own workload summary");
        }
    }
}
