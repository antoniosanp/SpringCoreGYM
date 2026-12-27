package antoniosanp.security;

import antoniosanp.monitoring.metrics.GymMetrics;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
public class AuthenticationEventListener {

    private final BruteForceProtectionService bruteForceProtectionService;
    private final GymMetrics gymMetrics;

    public AuthenticationEventListener(
            BruteForceProtectionService bruteForceProtectionService,
            GymMetrics gymMetrics
    ) {
        this.bruteForceProtectionService = bruteForceProtectionService;
        this.gymMetrics = gymMetrics;
    }

    @EventListener
    public void onBadCredentials(AuthenticationFailureBadCredentialsEvent event) {
        Authentication auth = event.getAuthentication();
        if (auth instanceof UsernamePasswordAuthenticationToken) {
            bruteForceProtectionService.recordFailedAttempt(auth.getName());
            gymMetrics.recordLoginFailure();
        }
    }

    @EventListener
    public void onAuthenticationSuccess(AuthenticationSuccessEvent event) {
        Authentication auth = event.getAuthentication();
        if (auth instanceof UsernamePasswordAuthenticationToken) {
            bruteForceProtectionService.recordSuccessfulLogin(auth.getName());
            gymMetrics.recordLoginSuccess();
        }
    }
}
