package antoniosanp.controller;

import antoniosanp.dto.request.ChangeLoginRequest;
import antoniosanp.dto.response.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import antoniosanp.service.AuthService;

@RestController
@RequestMapping("/api/v1/auth")
@Validated
@Tag(name = "Authentication", description = "Login and password management endpoints")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @Operation(summary = "Login", description = "Verify username and password credentials for a Trainee or Trainer")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Credentials verified"),
            @ApiResponse(responseCode = "400", description = "Missing or blank credentials",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Invalid username or password",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/login")
    public ResponseEntity<Void> login(
            @Parameter(description = "Account username", required = true, example = "John.Smith")
            @RequestParam("username") @NotBlank(message = "Username is required") String username,
            @Parameter(description = "Account password", required = true)
            @RequestParam("password") @NotBlank(message = "Password is required") String password
    ) {
        authService.authenticateUser(username, password);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Change Login", description = "Change password for an existing Trainee or Trainer account")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Password updated successfully"),
            @ApiResponse(responseCode = "400", description = "Validation error (e.g., new password equals old password)",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Invalid username or old password",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PutMapping("/login")
    public ResponseEntity<Void> changeLogin(@Valid @RequestBody ChangeLoginRequest request) {
        authService.changePassword(request);
        return ResponseEntity.ok().build();
    }
}
