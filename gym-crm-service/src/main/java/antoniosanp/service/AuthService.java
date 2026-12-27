package antoniosanp.service;

import antoniosanp.domain.User;
import antoniosanp.dto.request.ChangeLoginRequest;
import antoniosanp.exception.AccessDeniedException;
import antoniosanp.exception.AuthenticationException;
import antoniosanp.exception.ValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import antoniosanp.monitoring.metrics.GymMetrics;
import antoniosanp.repository.UserRepository;
import antoniosanp.validation.EntityValidator;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EntityValidator entityValidator;
    private final GymMetrics gymMetrics;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            EntityValidator entityValidator,
            GymMetrics gymMetrics
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.entityValidator = entityValidator;
        this.gymMetrics = gymMetrics;
    }

    @Transactional(readOnly = true)
    public boolean matchCredentials(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            return false;
        }
        return userRepository.findByUsername(username)
                .map(user -> passwordEncoder.matches(password, user.getPassword()))
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public void authenticateUser(String username, String password) {
        if (!matchCredentials(username, password)) {
            gymMetrics.recordLoginFailure();
            log.warn("Authentication failed for username={}", username);
            throw new AuthenticationException("Invalid credentials for username: " + username);
        }
        gymMetrics.recordLoginSuccess();
    }

    @Transactional
    public void changePassword(ChangeLoginRequest request) {
        if (request == null) {
            throw new ValidationException("Change login request cannot be null");
        }
        authenticateUser(request.username(), request.oldPassword());

        if (request.oldPassword().equals(request.newPassword())) {
            throw new ValidationException("New password must be different from the old password");
        }

        User user = userRepository.findByUsername(request.username())
                .orElseThrow(() -> new AuthenticationException("Invalid credentials for username: " + request.username()));
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        entityValidator.validate(user);

        userRepository.save(user);
        gymMetrics.recordPasswordChange();
        log.info("Password changed successfully for username={}", request.username());
    }

    public void verifyOwner(String authenticatedUsername, String targetUsername) {
        if (authenticatedUsername == null || !authenticatedUsername.equals(targetUsername)) {
            log.warn("Forbidden access attempt: authenticatedUser={} tried to access targetUser={}",
                    authenticatedUsername, targetUsername);
            throw new AccessDeniedException("You are not authorized to access resources of user: " + targetUsername);
        }
    }
}
