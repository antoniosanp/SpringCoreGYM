package antoniosanp.service;

import antoniosanp.domain.Trainer;
import antoniosanp.domain.TrainingType;
import antoniosanp.domain.User;
import antoniosanp.dto.request.ActivationStatusRequest;
import antoniosanp.dto.request.TrainerRegistrationRequest;
import antoniosanp.dto.request.UpdateTrainerRequest;
import antoniosanp.dto.response.RegistrationResponse;
import antoniosanp.dto.response.TrainerProfileResponse;
import antoniosanp.dto.response.UpdateTrainerResponse;
import antoniosanp.exception.EntityNotFoundException;
import antoniosanp.exception.InvalidStateException;
import antoniosanp.exception.ValidationException;
import antoniosanp.mapper.TrainerMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import antoniosanp.monitoring.metrics.GymMetrics;
import antoniosanp.repository.TrainerRepository;
import antoniosanp.repository.TrainingTypeRepository;
import antoniosanp.repository.UserRepository;
import antoniosanp.util.CredentialsGenerator;
import antoniosanp.validation.EntityValidator;

import java.util.List;

@Service
public class TrainerService {

    private static final Logger log = LoggerFactory.getLogger(TrainerService.class);

    private final TrainerRepository trainerRepository;
    private final TrainingTypeRepository trainingTypeRepository;
    private final UserRepository userRepository;
    private final TrainerMapper trainerMapper;
    private final CredentialsGenerator credentialsGenerator;
    private final PasswordEncoder passwordEncoder;
    private final EntityValidator entityValidator;
    private final GymMetrics gymMetrics;

    public TrainerService(
            TrainerRepository trainerRepository,
            TrainingTypeRepository trainingTypeRepository,
            UserRepository userRepository,
            TrainerMapper trainerMapper,
            CredentialsGenerator credentialsGenerator,
            PasswordEncoder passwordEncoder,
            EntityValidator entityValidator,
            GymMetrics gymMetrics
    ) {
        this.trainerRepository = trainerRepository;
        this.trainingTypeRepository = trainingTypeRepository;
        this.userRepository = userRepository;
        this.trainerMapper = trainerMapper;
        this.credentialsGenerator = credentialsGenerator;
        this.passwordEncoder = passwordEncoder;
        this.entityValidator = entityValidator;
        this.gymMetrics = gymMetrics;
    }

    @Transactional
    public RegistrationResponse register(TrainerRegistrationRequest request) {
        if (request == null) {
            throw new ValidationException("Trainer registration request cannot be null");
        }

        String specializationName = request.specialization().trim();
        TrainingType specialization = trainingTypeRepository.findByTrainingTypeNameIgnoreCase(specializationName)
                .orElseThrow(() -> new EntityNotFoundException("TrainingType not found: " + specializationName));

        Trainer trainer = trainerMapper.toEntity(request, specialization);
        User user = trainer.getUser();

        String baseUsername = user.getFirstName() + "." + user.getLastName();
        List<String> existingUsernames = userRepository.findUsernamesStartingWith(baseUsername);
        String rawPassword = credentialsGenerator.generatePassword();

        user.setUsername(credentialsGenerator.generateUsername(user.getFirstName(), user.getLastName(), existingUsernames));
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setIsActive(true);

        entityValidator.validate(trainer);

        Trainer saved = trainerRepository.save(trainer);
        gymMetrics.recordTrainerRegistration();
        log.info("Registered Trainer profile: id={}, username={}, specialization={}",
                saved.getId(), saved.getUser().getUsername(), specialization.getTrainingTypeName());
        return trainerMapper.toRegistrationResponse(saved, rawPassword);
    }

    @Transactional(readOnly = true)
    public TrainerProfileResponse getProfile(String username) {
        Trainer trainer = findTrainerOrThrow(username);
        log.info("Fetched Trainer profile: username={}", username);
        return trainerMapper.toProfileResponse(trainer);
    }

    @Transactional
    public UpdateTrainerResponse updateProfile(String pathUsername, UpdateTrainerRequest request) {
        if (request == null) {
            throw new ValidationException("Update trainer request cannot be null");
        }
        if (!pathUsername.equals(request.username())) {
            throw new ValidationException("Username cannot be changed and must match the path parameter");
        }

        Trainer existing = findTrainerOrThrow(pathUsername);

        if (request.specialization() != null && !request.specialization().isBlank()
                && !existing.getSpecialization().getTrainingTypeName().equalsIgnoreCase(request.specialization().trim())) {
            throw new ValidationException("Trainer specialization is read-only and cannot be changed");
        }

        User user = existing.getUser();
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setIsActive(request.isActive());

        entityValidator.validate(existing);

        Trainer saved = trainerRepository.save(existing);
        log.info("Updated Trainer profile: username={}", pathUsername);
        return trainerMapper.toUpdateResponse(saved);
    }

    @Transactional
    public void updateActivationStatus(String username, ActivationStatusRequest request) {
        if (request == null || request.isActive() == null) {
            throw new ValidationException("Active status is required");
        }

        Trainer existing = findTrainerOrThrow(username);
        boolean targetActive = request.isActive();
        boolean currentActive = Boolean.TRUE.equals(existing.getUser().getIsActive());

        if (targetActive == currentActive) {
            throw new InvalidStateException(
                    "Trainer is already " + (currentActive ? "active" : "inactive") + ": " + username
            );
        }

        existing.getUser().setIsActive(targetActive);
        trainerRepository.save(existing);
        log.info("{} Trainer profile: username={}", targetActive ? "Activated" : "Deactivated", username);
    }

    private Trainer findTrainerOrThrow(String username) {
        return trainerRepository.findByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("Trainer not found: " + username));
    }
}
