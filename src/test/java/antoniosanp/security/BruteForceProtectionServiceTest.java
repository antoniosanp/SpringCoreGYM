package antoniosanp.security;

import antoniosanp.dto.response.ErrorResponse;
import antoniosanp.exception.AccountLockedException;
import antoniosanp.exception.GlobalExceptionHandler;
import antoniosanp.monitoring.metrics.GymMetrics;
import antoniosanp.repository.TraineeRepository;
import antoniosanp.repository.TrainerRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class BruteForceProtectionServiceTest {

    private static final Instant START_INSTANT = Instant.parse("2026-12-19T19:00:00Z");

    @Mock
    private TraineeRepository traineeRepository;

    @Mock
    private TrainerRepository trainerRepository;

    private MutableClock clock;
    private BruteForceProtectionService bruteForceService;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(START_INSTANT);
        bruteForceService = new BruteForceProtectionService(3, 5, 100, clock);
    }

    @Test
    void constructorAndNullBlankInputs_shouldEnforceGuardrailsSafely() {
        assertThrows(IllegalArgumentException.class, () -> new BruteForceProtectionService(0, 5, 100, clock));
        assertThrows(IllegalArgumentException.class, () -> new BruteForceProtectionService(3, 0, 100, clock));
        assertThrows(IllegalArgumentException.class, () -> new BruteForceProtectionService(3, 5, 0, clock));

        assertDoesNotThrow(() -> bruteForceService.verifyNotLocked(null));
        assertDoesNotThrow(() -> bruteForceService.verifyNotLocked("   "));
        assertFalse(bruteForceService.isLocked(null));
        assertFalse(bruteForceService.isLocked("   "));
        bruteForceService.recordFailedAttempt(null);
        bruteForceService.recordFailedAttempt("   ");
        bruteForceService.recordSuccessfulLogin(null);
        bruteForceService.recordSuccessfulLogin("   ");
        assertEquals(0, bruteForceService.getFailedAttempts(null));
        assertEquals(0, bruteForceService.getFailedAttempts("   "));
    }

    @Test
    void threeUnsuccessfulLogins_shouldBlockUserForFiveMinutesAndAutoUnlockAfterExpiry() {
        bruteForceService.recordFailedAttempt("  John.Smith  ");
        assertEquals(1, bruteForceService.getFailedAttempts("John.Smith"));
        assertFalse(bruteForceService.isLocked("John.Smith"));
        assertDoesNotThrow(() -> bruteForceService.verifyNotLocked("John.Smith"));

        bruteForceService.recordFailedAttempt("John.Smith");
        assertEquals(2, bruteForceService.getFailedAttempts("John.Smith"));
        assertFalse(bruteForceService.isLocked("John.Smith"));

        // 3rd failure activates 5-minute lock
        bruteForceService.recordFailedAttempt("John.Smith");
        assertEquals(3, bruteForceService.getFailedAttempts("John.Smith"));
        assertTrue(bruteForceService.isLocked("John.Smith"));
        assertFalse(bruteForceService.isLocked("Sara.Lee"), "Other users must remain unlocked");

        AccountLockedException ex = assertThrows(
                AccountLockedException.class,
                () -> bruteForceService.verifyNotLocked("John.Smith")
        );
        assertEquals(START_INSTANT.plus(Duration.ofMinutes(5)), ex.getLockedUntil());
        assertEquals(300L, ex.getRetryAfterSeconds());

        // Calls during active lock must not bypass or extend the 5-minute window
        clock.advance(Duration.ofMinutes(4).plusSeconds(59).plusMillis(500));
        bruteForceService.recordFailedAttempt("John.Smith");
        bruteForceService.recordSuccessfulLogin("John.Smith");
        AccountLockedException nearEndEx = assertThrows(
                AccountLockedException.class,
                () -> bruteForceService.verifyNotLocked("John.Smith")
        );
        assertEquals(1L, nearEndEx.getRetryAfterSeconds());

        // At minute 5:00.000 the lock automatically expires
        clock.advance(Duration.ofMillis(500));
        assertFalse(bruteForceService.isLocked("John.Smith"));
        assertDoesNotThrow(() -> bruteForceService.verifyNotLocked("John.Smith"));
        assertEquals(0, bruteForceService.getFailedAttempts("John.Smith"));

        // Next failure begins a fresh counter at 1
        bruteForceService.recordFailedAttempt("John.Smith");
        assertEquals(1, bruteForceService.getFailedAttempts("John.Smith"));
        assertFalse(bruteForceService.isLocked("John.Smith"));
    }

    @Test
    void recordSuccessfulLogin_shouldResetFailedCounterBeforeLockThreshold() {
        bruteForceService.recordFailedAttempt("John.Smith");
        bruteForceService.recordFailedAttempt("John.Smith");
        assertEquals(2, bruteForceService.getFailedAttempts("John.Smith"));

        bruteForceService.recordSuccessfulLogin("John.Smith");
        assertEquals(0, bruteForceService.getFailedAttempts("John.Smith"));

        bruteForceService.recordFailedAttempt("John.Smith");
        bruteForceService.recordFailedAttempt("John.Smith");
        assertFalse(bruteForceService.isLocked("John.Smith"));
    }

    @Test
    void maxTrackedUsers_shouldEvictOldestEntryToPreventUnboundedMemoryGrowth() {
        BruteForceProtectionService boundedService = new BruteForceProtectionService(3, 5, 2, clock);

        boundedService.recordFailedAttempt("User.One");
        clock.advance(Duration.ofSeconds(1));
        boundedService.recordFailedAttempt("User.Two");
        clock.advance(Duration.ofSeconds(1));
        boundedService.recordFailedAttempt("User.Three");

        assertEquals(0, boundedService.getFailedAttempts("User.One"), "Oldest entry must be evicted at capacity");
        assertEquals(1, boundedService.getFailedAttempts("User.Two"));
        assertEquals(1, boundedService.getFailedAttempts("User.Three"));
    }

    @Test
    void eventListenerAndExceptionHandler_shouldRecordEventsAndMap429Response() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        GymMetrics metrics = new GymMetrics(registry, traineeRepository, trainerRepository);
        AuthenticationEventListener listener = new AuthenticationEventListener(bruteForceService, metrics);

        UsernamePasswordAuthenticationToken authToken =
                new UsernamePasswordAuthenticationToken("John.Smith", "WrongPass");

        listener.onBadCredentials(new AuthenticationFailureBadCredentialsEvent(
                authToken, new BadCredentialsException("Bad credentials")));
        listener.onBadCredentials(new AuthenticationFailureBadCredentialsEvent(
                new TestingAuthenticationToken("Ignored.User", "pass"), new BadCredentialsException("Ignored")));

        assertEquals(1, bruteForceService.getFailedAttempts("John.Smith"));
        assertEquals(0, bruteForceService.getFailedAttempts("Ignored.User"));
        assertEquals(1.0, registry.get(GymMetrics.METRIC_LOGIN_ATTEMPTS).tag("outcome", "failure").counter().count());

        listener.onAuthenticationSuccess(new AuthenticationSuccessEvent(authToken));
        assertEquals(0, bruteForceService.getFailedAttempts("John.Smith"));
        assertEquals(1.0, registry.get(GymMetrics.METRIC_LOGIN_ATTEMPTS).tag("outcome", "success").counter().count());

        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        AccountLockedException lockEx = new AccountLockedException(
                "Blocked for 5 minutes", START_INSTANT.plusSeconds(300), 300L
        );

        ResponseEntity<ErrorResponse> response = handler.handleAccountLocked(lockEx, request);
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, response.getStatusCode());
        assertEquals("300", response.getHeaders().getFirst(HttpHeaders.RETRY_AFTER));
        assertNotNull(response.getBody());
        assertEquals(429, response.getBody().status());
        assertEquals("Blocked for 5 minutes", response.getBody().message());
    }

    private static final class MutableClock extends Clock {
        private Instant current;

        private MutableClock(Instant initial) {
            this.current = initial;
        }

        void advance(Duration duration) {
            this.current = this.current.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}
