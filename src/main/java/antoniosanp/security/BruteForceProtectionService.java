package antoniosanp.security;

import antoniosanp.exception.AccountLockedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class BruteForceProtectionService {

    private static final Logger log = LoggerFactory.getLogger(BruteForceProtectionService.class);

    private final int maxAttempts;
    private final Duration lockDuration;
    private final int maxTrackedUsers;
    private final Clock clock;
    private final ConcurrentHashMap<String, AttemptRecord> attemptsByUsername = new ConcurrentHashMap<>();

    public BruteForceProtectionService(
            @Value("${gym.security.brute-force.max-attempts:3}") int maxAttempts,
            @Value("${gym.security.brute-force.lock-duration-minutes:5}") long lockDurationMinutes,
            @Value("${gym.security.brute-force.max-tracked-users:10000}") int maxTrackedUsers,
            Clock clock
    ) {
        if (maxAttempts <= 0) {
            throw new IllegalArgumentException("Brute-force maxAttempts must be positive");
        }
        if (lockDurationMinutes <= 0) {
            throw new IllegalArgumentException("Brute-force lockDurationMinutes must be positive");
        }
        if (maxTrackedUsers <= 0) {
            throw new IllegalArgumentException("Brute-force maxTrackedUsers must be positive");
        }
        this.maxAttempts = maxAttempts;
        this.lockDuration = Duration.ofMinutes(lockDurationMinutes);
        this.maxTrackedUsers = maxTrackedUsers;
        this.clock = clock;
    }

    public void verifyNotLocked(String username) {
        if (username == null || username.isBlank()) {
            return;
        }
        String key = username.trim();
        Instant now = clock.instant();

        AttemptRecord current = attemptsByUsername.computeIfPresent(key, (k, existing) -> {
            if (existing.lockedUntil() != null && !now.isBefore(existing.lockedUntil())) {
                return null;
            }
            return existing;
        });

        if (current != null && current.lockedUntil() != null && now.isBefore(current.lockedUntil())) {
            long remainingMillis = Duration.between(now, current.lockedUntil()).toMillis();
            long retryAfterSeconds = Math.max(1L, (remainingMillis + 999L) / 1000L);
            throw new AccountLockedException(
                    "User account '" + key + "' is blocked for " + lockDuration.toMinutes()
                            + " minutes after " + maxAttempts + " unsuccessful login attempts. Try again in "
                            + retryAfterSeconds + " seconds",
                    current.lockedUntil(),
                    retryAfterSeconds
            );
        }
    }

    public boolean isLocked(String username) {
        if (username == null || username.isBlank()) {
            return false;
        }
        String key = username.trim();
        Instant now = clock.instant();

        AttemptRecord current = attemptsByUsername.computeIfPresent(key, (k, existing) -> {
            if (existing.lockedUntil() != null && !now.isBefore(existing.lockedUntil())) {
                return null;
            }
            return existing;
        });

        return current != null && current.lockedUntil() != null && now.isBefore(current.lockedUntil());
    }

    public void recordFailedAttempt(String username) {
        if (username == null || username.isBlank()) {
            return;
        }
        String key = username.trim();
        Instant now = clock.instant();

        if (!attemptsByUsername.containsKey(key) && attemptsByUsername.size() >= maxTrackedUsers) {
            enforceCapacityBound(now);
        }

        attemptsByUsername.compute(key, (k, existing) -> {
            if (existing != null && existing.lockedUntil() != null) {
                if (now.isBefore(existing.lockedUntil())) {
                    return existing;
                }
                existing = null;
            }

            int nextCount = (existing == null ? 0 : existing.failedAttempts()) + 1;
            if (nextCount >= maxAttempts) {
                Instant lockedUntil = now.plus(lockDuration);
                log.warn("Brute-force lock activated for username={} until {} after {} failed attempts",
                        key, lockedUntil, nextCount);
                return new AttemptRecord(nextCount, now, lockedUntil);
            }
            return new AttemptRecord(nextCount, now, null);
        });
    }

    public void recordSuccessfulLogin(String username) {
        if (username == null || username.isBlank()) {
            return;
        }
        String key = username.trim();
        Instant now = clock.instant();

        attemptsByUsername.computeIfPresent(key, (k, existing) -> {
            if (existing.lockedUntil() != null && now.isBefore(existing.lockedUntil())) {
                return existing;
            }
            return null;
        });
    }

    public int getFailedAttempts(String username) {
        if (username == null || username.isBlank()) {
            return 0;
        }
        String key = username.trim();
        Instant now = clock.instant();

        AttemptRecord current = attemptsByUsername.get(key);
        if (current == null) {
            return 0;
        }
        if (current.lockedUntil() != null && !now.isBefore(current.lockedUntil())) {
            attemptsByUsername.remove(key, current);
            return 0;
        }
        return current.failedAttempts();
    }

    private void enforceCapacityBound(Instant now) {
        attemptsByUsername.entrySet().removeIf(entry -> {
            AttemptRecord rec = entry.getValue();
            return rec.lockedUntil() != null && !now.isBefore(rec.lockedUntil());
        });

        if (attemptsByUsername.size() >= maxTrackedUsers) {
            attemptsByUsername.entrySet().stream()
                    .min(Comparator.comparing(e -> e.getValue().lastFailureAt()))
                    .map(Map.Entry::getKey)
                    .ifPresent(attemptsByUsername::remove);
        }
    }

    private record AttemptRecord(
            int failedAttempts,
            Instant lastFailureAt,
            Instant lockedUntil
    ) {
    }
}
