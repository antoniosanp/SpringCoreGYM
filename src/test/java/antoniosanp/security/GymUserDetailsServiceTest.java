package antoniosanp.security;

import antoniosanp.config.PasswordConfig;
import antoniosanp.domain.User;
import antoniosanp.repository.TraineeRepository;
import antoniosanp.repository.TrainerRepository;
import antoniosanp.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GymUserDetailsServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private TraineeRepository traineeRepository;

    @Mock
    private TrainerRepository trainerRepository;

    private GymUserDetailsService userDetailsService;

    @BeforeEach
    void setUp() {
        userDetailsService = new GymUserDetailsService(userRepository, traineeRepository, trainerRepository);
    }

    @Test
    void loadUserByUsername_shouldReturnTraineePrincipalWithTraineeAuthority() {
        User user = new User(10L, "John", "Smith", "John.Smith", "$2a$10$hashedPasswordValue", true);
        when(userRepository.findByUsername("John.Smith")).thenReturn(Optional.of(user));
        when(traineeRepository.existsByUserId(10L)).thenReturn(true);

        UserDetails details = userDetailsService.loadUserByUsername("  John.Smith  ");

        GymUserPrincipal principal = assertInstanceOf(GymUserPrincipal.class, details);
        assertEquals(10L, principal.getUserId());
        assertEquals("John.Smith", principal.getUsername());
        assertEquals("$2a$10$hashedPasswordValue", principal.getPassword());
        assertEquals(GymRole.TRAINEE, principal.getRole());
        assertTrue(principal.isActive());
        assertTrue(principal.isEnabled());
        assertTrue(principal.isAccountNonLocked());
        assertTrue(principal.isAccountNonExpired());
        assertTrue(principal.isCredentialsNonExpired());
        assertEquals(
                "ROLE_TRAINEE",
                principal.getAuthorities().stream().map(GrantedAuthority::getAuthority).findFirst().orElseThrow()
        );
        verify(trainerRepository, never()).existsByUserId(anyLong());
    }

    @Test
    void loadUserByUsername_shouldReturnTrainerPrincipalAndKeepSpringEnabledWhenDomainInactive() {
        User inactiveTrainer = new User(20L, "Michael", "Brown", "Michael.Brown", "$2a$10$trainerHash", false);
        when(userRepository.findByUsername("Michael.Brown")).thenReturn(Optional.of(inactiveTrainer));
        when(traineeRepository.existsByUserId(20L)).thenReturn(false);
        when(trainerRepository.existsByUserId(20L)).thenReturn(true);

        GymUserPrincipal principal = assertInstanceOf(
                GymUserPrincipal.class,
                userDetailsService.loadUserByUsername("Michael.Brown")
        );

        assertEquals(GymRole.TRAINER, principal.getRole());
        assertFalse(principal.isActive());
        assertTrue(principal.isEnabled());
        assertEquals(
                "ROLE_TRAINER",
                principal.getAuthorities().stream().map(GrantedAuthority::getAuthority).findFirst().orElseThrow()
        );

        GymUserPrincipal lockedPrincipal = GymUserPrincipal.from(inactiveTrainer, GymRole.TRAINER, false);
        assertFalse(lockedPrincipal.isAccountNonLocked());
    }

    @Test
    void loadUserByUsername_shouldThrowUsernameNotFoundForBlankMissingOrOrphanUser() {
        assertThrows(UsernameNotFoundException.class, () -> userDetailsService.loadUserByUsername(null));
        assertThrows(UsernameNotFoundException.class, () -> userDetailsService.loadUserByUsername("   "));

        when(userRepository.findByUsername("Missing.User")).thenReturn(Optional.empty());
        assertThrows(UsernameNotFoundException.class, () -> userDetailsService.loadUserByUsername("Missing.User"));

        User orphan = new User(99L, "Orphan", "User", "Orphan.User", "$2a$10$hash", true);
        when(userRepository.findByUsername("Orphan.User")).thenReturn(Optional.of(orphan));
        when(traineeRepository.existsByUserId(99L)).thenReturn(false);
        when(trainerRepository.existsByUserId(99L)).thenReturn(false);
        assertThrows(UsernameNotFoundException.class, () -> userDetailsService.loadUserByUsername("Orphan.User"));
    }

    @Test
    void passwordConfig_shouldProduceUniqueSaltedBcryptHashesWithinColumnLimit() {
        PasswordEncoder encoder = new PasswordConfig().passwordEncoder();

        String hash1 = encoder.encode("Secret1234");
        String hash2 = encoder.encode("Secret1234");

        assertNotNull(hash1);
        assertNotEquals("Secret1234", hash1);
        assertNotEquals(hash1, hash2, "Each BCrypt hash must include a unique random salt");
        assertEquals(60, hash1.length());
        assertTrue(encoder.matches("Secret1234", hash1));
        assertTrue(encoder.matches("Secret1234", hash2));
        assertFalse(encoder.matches("WrongPass", hash1));
    }
}
