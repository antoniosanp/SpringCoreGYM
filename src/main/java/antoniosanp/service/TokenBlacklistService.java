package antoniosanp.service;

import antoniosanp.domain.RevokedToken;
import antoniosanp.domain.TokenType;
import antoniosanp.exception.ValidationException;
import antoniosanp.repository.RevokedTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
public class TokenBlacklistService {

    private static final Logger log = LoggerFactory.getLogger(TokenBlacklistService.class);

    private final RevokedTokenRepository revokedTokenRepository;
    private final Clock clock;

    public TokenBlacklistService(RevokedTokenRepository revokedTokenRepository, Clock clock) {
        this.revokedTokenRepository = revokedTokenRepository;
        this.clock = clock;
    }

    @Transactional
    public boolean revokeToken(String jti, String username, TokenType tokenType, Instant expiresAt) {
        if (jti == null || jti.isBlank()) {
            throw new ValidationException("Token JTI is required for revocation");
        }
        if (username == null || username.isBlank()) {
            throw new ValidationException("Username is required for token revocation");
        }
        if (tokenType == null) {
            throw new ValidationException("Token type is required for token revocation");
        }
        if (expiresAt == null) {
            throw new ValidationException("Token expiration timestamp is required for revocation");
        }

        String normalizedJti = jti.trim();
        if (revokedTokenRepository.existsByJti(normalizedJti)) {
            log.debug("Token already present in blacklist: jti={}, type={}", normalizedJti, tokenType);
            return false;
        }

        RevokedToken revokedToken = new RevokedToken(
                null,
                normalizedJti,
                username.trim(),
                tokenType,
                expiresAt,
                clock.instant()
        );
        revokedTokenRepository.save(revokedToken);
        log.info("Token added to blacklist: jti={}, username={}, type={}, expiresAt={}",
                normalizedJti, revokedToken.getUsername(), tokenType, expiresAt);
        return true;
    }

    @Transactional(readOnly = true)
    public boolean isRevoked(String jti) {
        if (jti == null || jti.isBlank()) {
            return false;
        }
        return revokedTokenRepository.existsByJti(jti.trim());
    }

    @Scheduled(cron = "${gym.security.blacklist.cleanup-cron:0 */30 * * * *}")
    @Transactional
    public void scheduledCleanup() {
        purgeExpiredTokens();
    }

    @Transactional
    public int purgeExpiredTokens() {
        Instant cutoff = clock.instant();
        int deletedCount = revokedTokenRepository.deleteExpiredTokens(cutoff);
        if (deletedCount > 0) {
            log.info("Purged {} expired tokens from blacklist (cutoff={})", deletedCount, cutoff);
        } else {
            log.debug("Blacklist cleanup completed: no expired tokens found (cutoff={})", cutoff);
        }
        return deletedCount;
    }
}
