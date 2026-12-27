package antoniosanp.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

@Entity
@Table(name = "revoked_tokens")
public class RevokedToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Token JTI is required")
    @Column(name = "jti", nullable = false, unique = true, updatable = false, length = 64)
    private String jti;

    @NotBlank(message = "Username is required")
    @Column(name = "username", nullable = false, updatable = false, length = 150)
    private String username;

    @NotNull(message = "Token type is required")
    @Enumerated(EnumType.STRING)
    @Column(name = "token_type", nullable = false, updatable = false, length = 20)
    private TokenType tokenType;

    @NotNull(message = "Expiration timestamp is required")
    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @NotNull(message = "Revocation timestamp is required")
    @Column(name = "revoked_at", nullable = false, updatable = false)
    private Instant revokedAt;

    public RevokedToken() {
    }

    public RevokedToken(
            Long id,
            String jti,
            String username,
            TokenType tokenType,
            Instant expiresAt,
            Instant revokedAt
    ) {
        this.id = id;
        this.jti = jti;
        this.username = username;
        this.tokenType = tokenType;
        this.expiresAt = expiresAt;
        this.revokedAt = revokedAt;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getJti() {
        return jti;
    }

    public void setJti(String jti) {
        this.jti = jti;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public TokenType getTokenType() {
        return tokenType;
    }

    public void setTokenType(TokenType tokenType) {
        this.tokenType = tokenType;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public void setRevokedAt(Instant revokedAt) {
        this.revokedAt = revokedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof RevokedToken other)) {
            return false;
        }
        return id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "RevokedToken{" +
                "id=" + id +
                ", jti='" + jti + '\'' +
                ", username='" + username + '\'' +
                ", tokenType=" + tokenType +
                ", expiresAt=" + expiresAt +
                ", revokedAt=" + revokedAt +
                '}';
    }
}
