package antoniosanp.exception;

import java.time.Instant;

public class AccountLockedException extends RuntimeException {

    private final Instant lockedUntil;
    private final long retryAfterSeconds;

    public AccountLockedException(String message, Instant lockedUntil, long retryAfterSeconds) {
        super(message);
        this.lockedUntil = lockedUntil;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public Instant getLockedUntil() {
        return lockedUntil;
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
