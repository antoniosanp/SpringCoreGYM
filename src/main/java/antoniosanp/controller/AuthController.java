package antoniosanp.controller;

import antoniosanp.config.OpenApiConfig;
import antoniosanp.dto.request.ChangeLoginRequest;
import antoniosanp.dto.request.LoginRequest;
import antoniosanp.dto.request.RefreshTokenRequest;
import antoniosanp.dto.response.AuthTokenResponse;
import antoniosanp.dto.response.ErrorResponse;
import antoniosanp.security.JwtAuthenticationFilter;
import antoniosanp.security.JwtAuthenticationService;
import antoniosanp.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Validated
@Tag(name = "Authentication", description = "JWT Login, token refresh, logout, and password management endpoints")
public class AuthController {

    private final AuthService authService;
    private final JwtAuthenticationService jwtAuthenticationService;

    public AuthController(AuthService authService, JwtAuthenticationService jwtAuthenticationService) {
        this.authService = authService;
        this.jwtAuthenticationService = jwtAuthenticationService;
    }

    @Operation(
            summary = "Login",
            description = "Authenticate Trainee or Trainer credentials via Spring Security and issue an Access + Refresh JWT pair"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Authenticated; JWT pair issued"),
            @ApiResponse(responseCode = "400", description = "Missing or blank credentials",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Invalid username or password",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "429", description = "User temporarily blocked after 3 unsuccessful logins",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/login")
    public ResponseEntity<AuthTokenResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthTokenResponse tokens = jwtAuthenticationService.login(request);
        return ResponseEntity.ok()
                .header(HttpHeaders.AUTHORIZATION, JwtAuthenticationFilter.BEARER_PREFIX + tokens.accessToken())
                .body(tokens);
    }

    @Operation(
            summary = "Refresh JWT Token",
            description = "Rotates a single-use Refresh Token (revoking the consumed token in the database blacklist) and issues a new JWT pair"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Token pair rotated"),
            @ApiResponse(responseCode = "400", description = "Missing or blank refresh token",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Invalid, expired, or already-used refresh token",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/refresh")
    public ResponseEntity<AuthTokenResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        AuthTokenResponse tokens = jwtAuthenticationService.refresh(request);
        return ResponseEntity.ok()
                .header(HttpHeaders.AUTHORIZATION, JwtAuthenticationFilter.BEARER_PREFIX + tokens.accessToken())
                .body(tokens);
    }

    @Operation(
            summary = "Change Login",
            description = "Change password for the currently authenticated Trainee or Trainer account",
            security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Password updated successfully"),
            @ApiResponse(responseCode = "400", description = "Validation error (e.g., new password equals old password)",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Missing/invalid JWT or wrong old password",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Authenticated user does not own the target account",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PutMapping("/login")
    public ResponseEntity<Void> changeLogin(
            @Valid @RequestBody ChangeLoginRequest request,
            @Parameter(hidden = true) Authentication authentication
    ) {
        String authUser = authentication != null ? authentication.getName() : null;
        authService.verifyOwner(authUser, request.username());
        authService.changePassword(request);
        return ResponseEntity.ok().build();
    }
}
