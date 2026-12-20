package antoniosanp.security;

import antoniosanp.domain.User;
import antoniosanp.repository.TraineeRepository;
import antoniosanp.repository.TrainerRepository;
import antoniosanp.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GymUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final TraineeRepository traineeRepository;
    private final TrainerRepository trainerRepository;

    public GymUserDetailsService(
            UserRepository userRepository,
            TraineeRepository traineeRepository,
            TrainerRepository trainerRepository
    ) {
        this.userRepository = userRepository;
        this.traineeRepository = traineeRepository;
        this.trainerRepository = trainerRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        if (username == null || username.isBlank()) {
            throw new UsernameNotFoundException("Username cannot be null or blank");
        }

        String normalizedUsername = username.trim();
        User user = userRepository.findByUsername(normalizedUsername)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + normalizedUsername));

        GymRole role = resolveRole(user);
        return GymUserPrincipal.from(user, role);
    }

    private GymRole resolveRole(User user) {
        if (traineeRepository.existsByUserId(user.getId())) {
            return GymRole.TRAINEE;
        }
        if (trainerRepository.existsByUserId(user.getId())) {
            return GymRole.TRAINER;
        }
        throw new UsernameNotFoundException("No Trainee or Trainer profile found for user: " + user.getUsername());
    }
}
