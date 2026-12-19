package antoniosanp.security;

import antoniosanp.domain.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

public final class GymUserPrincipal implements UserDetails {

    private final Long userId;
    private final String username;
    private final String password;
    private final boolean active;
    private final boolean accountNonLocked;
    private final GymRole role;
    private final List<GrantedAuthority> authorities;

    public GymUserPrincipal(
            Long userId,
            String username,
            String password,
            boolean active,
            boolean accountNonLocked,
            GymRole role
    ) {
        this.userId = userId;
        this.username = Objects.requireNonNull(username, "username cannot be null");
        this.password = Objects.requireNonNull(password, "password cannot be null");
        this.active = active;
        this.accountNonLocked = accountNonLocked;
        this.role = Objects.requireNonNull(role, "role cannot be null");
        this.authorities = List.of(new SimpleGrantedAuthority(role.authority()));
    }

    public static GymUserPrincipal from(User user, GymRole role) {
        return from(user, role, true);
    }

    public static GymUserPrincipal from(User user, GymRole role, boolean accountNonLocked) {
        Objects.requireNonNull(user, "user cannot be null");
        return new GymUserPrincipal(
                user.getId(),
                user.getUsername(),
                user.getPassword(),
                Boolean.TRUE.equals(user.getIsActive()),
                accountNonLocked,
                role
        );
    }

    public Long getUserId() {
        return userId;
    }

    public boolean isActive() {
        return active;
    }

    public GymRole getRole() {
        return role;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return accountNonLocked;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}
