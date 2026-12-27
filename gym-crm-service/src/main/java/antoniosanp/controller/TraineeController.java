package antoniosanp.controller;

import antoniosanp.config.OpenApiConfig;
import antoniosanp.dto.request.ActivationStatusRequest;
import antoniosanp.dto.request.TraineeRegistrationRequest;
import antoniosanp.dto.request.UpdateTraineeRequest;
import antoniosanp.dto.request.UpdateTraineeTrainersRequest;
import antoniosanp.dto.response.ErrorResponse;
import antoniosanp.dto.response.RegistrationResponse;
import antoniosanp.dto.response.TraineeProfileResponse;
import antoniosanp.dto.response.TraineeTrainingResponse;
import antoniosanp.dto.response.TrainerSummaryResponse;
import antoniosanp.dto.response.UpdateTraineeResponse;
import antoniosanp.security.GymRole;
import antoniosanp.security.JwtAuthenticationFilter;
import antoniosanp.security.JwtService;
import antoniosanp.security.TokenPair;
import antoniosanp.service.AuthService;
import antoniosanp.service.TraineeService;
import antoniosanp.service.TrainingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/trainees")
@Validated
@Tag(name = "Trainees", description = "Trainee registration, profile, trainer assignments, and training history")
public class TraineeController {

    private final TraineeService traineeService;
    private final TrainingService trainingService;
    private final AuthService authService;
    private final JwtService jwtService;

    public TraineeController(
            TraineeService traineeService,
            TrainingService trainingService,
            AuthService authService,
            JwtService jwtService
    ) {
        this.traineeService = traineeService;
        this.trainingService = trainingService;
        this.authService = authService;
        this.jwtService = jwtService;
    }

    @Operation(
            summary = "Trainee Registration",
            description = "Register a new Trainee profile, generate credentials, and issue an initial Bearer JWT pair"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Trainee registered and JWT issued"),
            @ApiResponse(responseCode = "400", description = "Validation error",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping
    public ResponseEntity<RegistrationResponse> register(@Valid @RequestBody TraineeRegistrationRequest request) {
        RegistrationResponse created = traineeService.register(request);
        TokenPair tokens = jwtService.issueTokenPair(created.username(), GymRole.TRAINEE);
        RegistrationResponse response = RegistrationResponse.withTokens(
                created.username(),
                created.password(),
                tokens
        );
        URI location = URI.create("/api/v1/trainees/" + created.username());
        return ResponseEntity.created(location)
                .header(HttpHeaders.AUTHORIZATION, JwtAuthenticationFilter.BEARER_PREFIX + tokens.accessToken())
                .body(response);
    }

    @Operation(summary = "Get Trainee Profile", security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Profile retrieved"),
            @ApiResponse(responseCode = "401", description = "Authentication failed",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Access denied",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Trainee not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/{username}")
    public ResponseEntity<TraineeProfileResponse> getProfile(
            @PathVariable("username") String username,
            @Parameter(hidden = true) Authentication authentication
    ) {
        authService.verifyOwner(extractUsername(authentication), username);
        return ResponseEntity.ok(traineeService.getProfile(username));
    }

    @Operation(summary = "Update Trainee Profile", security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Profile updated"),
            @ApiResponse(responseCode = "400", description = "Validation error",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Authentication failed",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Access denied",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Trainee not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PutMapping("/{username}")
    public ResponseEntity<UpdateTraineeResponse> updateProfile(
            @PathVariable("username") String username,
            @Valid @RequestBody UpdateTraineeRequest request,
            @Parameter(hidden = true) Authentication authentication
    ) {
        authService.verifyOwner(extractUsername(authentication), username);
        return ResponseEntity.ok(traineeService.updateProfile(username, request));
    }

    @Operation(
            summary = "Delete Trainee Profile",
            description = "Hard-deletes the Trainee profile and cascade-deletes all associated trainings",
            security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Trainee deleted"),
            @ApiResponse(responseCode = "401", description = "Authentication failed",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Access denied",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Trainee not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @DeleteMapping("/{username}")
    public ResponseEntity<Void> deleteProfile(
            @PathVariable("username") String username,
            @Parameter(hidden = true) Authentication authentication
    ) {
        authService.verifyOwner(extractUsername(authentication), username);
        traineeService.deleteProfile(username);
        return ResponseEntity.ok().build();
    }

    @Operation(
            summary = "Get Unassigned Active Trainers",
            description = "Returns all active trainers not currently assigned to the specified Trainee",
            security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Unassigned active trainers retrieved"),
            @ApiResponse(responseCode = "401", description = "Authentication failed",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Access denied",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Trainee not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/{username}/unassigned-trainers")
    public ResponseEntity<List<TrainerSummaryResponse>> getUnassignedActiveTrainers(
            @PathVariable("username") String username,
            @Parameter(hidden = true) Authentication authentication
    ) {
        authService.verifyOwner(extractUsername(authentication), username);
        return ResponseEntity.ok(traineeService.getUnassignedActiveTrainers(username));
    }

    @Operation(
            summary = "Update Trainee's Trainer List",
            description = "Replaces the list of trainers assigned to the Trainee",
            security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Trainer list updated"),
            @ApiResponse(responseCode = "400", description = "Validation error",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Authentication failed",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Access denied",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Trainee or one of the trainers not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PutMapping("/{username}/trainers")
    public ResponseEntity<List<TrainerSummaryResponse>> updateTrainersList(
            @PathVariable("username") String username,
            @Valid @RequestBody UpdateTraineeTrainersRequest request,
            @Parameter(hidden = true) Authentication authentication
    ) {
        authService.verifyOwner(extractUsername(authentication), username);
        return ResponseEntity.ok(traineeService.updateTrainersList(username, request));
    }

    @Operation(
            summary = "Get Trainee Trainings List",
            description = "Returns trainings for the Trainee filtered by optional period, trainer name, and training type",
            security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Trainings retrieved"),
            @ApiResponse(responseCode = "400", description = "Invalid filter criteria",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Authentication failed",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Access denied",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Trainee not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/{username}/trainings")
    public ResponseEntity<List<TraineeTrainingResponse>> getTraineeTrainings(
            @PathVariable("username") String username,
            @Parameter(description = "Start date (inclusive, YYYY-MM-DD)", example = "2026-01-01")
            @RequestParam(name = "periodFrom", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodFrom,
            @Parameter(description = "End date (inclusive, YYYY-MM-DD)", example = "2026-12-31")
            @RequestParam(name = "periodTo", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodTo,
            @Parameter(description = "Optional trainer name or username filter")
            @RequestParam(name = "trainerName", required = false) String trainerName,
            @Parameter(description = "Optional training type name filter", example = "FITNESS")
            @RequestParam(name = "trainingType", required = false) String trainingType,
            @Parameter(hidden = true) Authentication authentication
    ) {
        authService.verifyOwner(extractUsername(authentication), username);
        return ResponseEntity.ok(
                trainingService.getTraineeTrainings(username, periodFrom, periodTo, trainerName, trainingType)
        );
    }

    @Operation(
            summary = "Activate/De-Activate Trainee",
            description = "Non-idempotent activation status toggle for a Trainee profile",
            security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Status updated"),
            @ApiResponse(responseCode = "400", description = "Validation error",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Authentication failed",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Access denied",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Trainee not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Trainee is already in the requested state",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PatchMapping("/{username}/status")
    public ResponseEntity<Void> updateStatus(
            @PathVariable("username") String username,
            @Valid @RequestBody ActivationStatusRequest request,
            @Parameter(hidden = true) Authentication authentication
    ) {
        authService.verifyOwner(extractUsername(authentication), username);
        traineeService.updateActivationStatus(username, request);
        return ResponseEntity.ok().build();
    }

    private String extractUsername(Authentication authentication) {
        return authentication != null ? authentication.getName() : null;
    }
}
