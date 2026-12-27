package antoniosanp.controller;

import antoniosanp.config.OpenApiConfig;
import antoniosanp.dto.request.ActivationStatusRequest;
import antoniosanp.dto.request.TrainerRegistrationRequest;
import antoniosanp.dto.request.UpdateTrainerRequest;
import antoniosanp.dto.response.ErrorResponse;
import antoniosanp.dto.response.RegistrationResponse;
import antoniosanp.dto.response.TrainerProfileResponse;
import antoniosanp.dto.response.TrainerTrainingResponse;
import antoniosanp.dto.response.UpdateTrainerResponse;
import antoniosanp.security.GymRole;
import antoniosanp.security.JwtAuthenticationFilter;
import antoniosanp.security.JwtService;
import antoniosanp.security.TokenPair;
import antoniosanp.service.AuthService;
import antoniosanp.service.TrainerService;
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
@RequestMapping("/api/v1/trainers")
@Validated
@Tag(name = "Trainers", description = "Trainer registration, profile, and training history endpoints")
public class TrainerController {

    private final TrainerService trainerService;
    private final TrainingService trainingService;
    private final AuthService authService;
    private final JwtService jwtService;

    public TrainerController(
            TrainerService trainerService,
            TrainingService trainingService,
            AuthService authService,
            JwtService jwtService
    ) {
        this.trainerService = trainerService;
        this.trainingService = trainingService;
        this.authService = authService;
        this.jwtService = jwtService;
    }

    @Operation(
            summary = "Trainer Registration",
            description = "Register a new Trainer profile, generate credentials, and issue an initial Bearer JWT pair"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Trainer registered and JWT issued"),
            @ApiResponse(responseCode = "400", description = "Validation error",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Training type specialization not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping
    public ResponseEntity<RegistrationResponse> register(@Valid @RequestBody TrainerRegistrationRequest request) {
        RegistrationResponse created = trainerService.register(request);
        TokenPair tokens = jwtService.issueTokenPair(created.username(), GymRole.TRAINER);
        RegistrationResponse response = RegistrationResponse.withTokens(
                created.username(),
                created.password(),
                tokens
        );
        URI location = URI.create("/api/v1/trainers/" + created.username());
        return ResponseEntity.created(location)
                .header(HttpHeaders.AUTHORIZATION, JwtAuthenticationFilter.BEARER_PREFIX + tokens.accessToken())
                .body(response);
    }

    @Operation(summary = "Get Trainer Profile", security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Profile retrieved"),
            @ApiResponse(responseCode = "401", description = "Authentication failed",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Access denied",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Trainer not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/{username}")
    public ResponseEntity<TrainerProfileResponse> getProfile(
            @PathVariable("username") String username,
            @Parameter(hidden = true) Authentication authentication
    ) {
        authService.verifyOwner(extractUsername(authentication), username);
        return ResponseEntity.ok(trainerService.getProfile(username));
    }

    @Operation(
            summary = "Update Trainer Profile",
            description = "Updates Trainer profile fields; specialization is read-only",
            security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Profile updated"),
            @ApiResponse(responseCode = "400", description = "Validation error or attempt to change specialization",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Authentication failed",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Access denied",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Trainer not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PutMapping("/{username}")
    public ResponseEntity<UpdateTrainerResponse> updateProfile(
            @PathVariable("username") String username,
            @Valid @RequestBody UpdateTrainerRequest request,
            @Parameter(hidden = true) Authentication authentication
    ) {
        authService.verifyOwner(extractUsername(authentication), username);
        return ResponseEntity.ok(trainerService.updateProfile(username, request));
    }

    @Operation(
            summary = "Get Trainer Trainings List",
            description = "Returns trainings for the Trainer filtered by optional period and trainee name",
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
            @ApiResponse(responseCode = "404", description = "Trainer not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/{username}/trainings")
    public ResponseEntity<List<TrainerTrainingResponse>> getTrainerTrainings(
            @PathVariable("username") String username,
            @Parameter(description = "Start date (inclusive, YYYY-MM-DD)", example = "2026-01-01")
            @RequestParam(name = "periodFrom", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodFrom,
            @Parameter(description = "End date (inclusive, YYYY-MM-DD)", example = "2026-12-31")
            @RequestParam(name = "periodTo", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodTo,
            @Parameter(description = "Optional trainee name or username filter")
            @RequestParam(name = "traineeName", required = false) String traineeName,
            @Parameter(hidden = true) Authentication authentication
    ) {
        authService.verifyOwner(extractUsername(authentication), username);
        return ResponseEntity.ok(
                trainingService.getTrainerTrainings(username, periodFrom, periodTo, traineeName)
        );
    }

    @Operation(
            summary = "Activate/De-Activate Trainer",
            description = "Non-idempotent activation status toggle for a Trainer profile",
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
            @ApiResponse(responseCode = "404", description = "Trainer not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Trainer is already in the requested state",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PatchMapping("/{username}/status")
    public ResponseEntity<Void> updateStatus(
            @PathVariable("username") String username,
            @Valid @RequestBody ActivationStatusRequest request,
            @Parameter(hidden = true) Authentication authentication
    ) {
        authService.verifyOwner(extractUsername(authentication), username);
        trainerService.updateActivationStatus(username, request);
        return ResponseEntity.ok().build();
    }

    private String extractUsername(Authentication authentication) {
        return authentication != null ? authentication.getName() : null;
    }
}
