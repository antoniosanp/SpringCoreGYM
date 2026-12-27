package antoniosanp.service;

import antoniosanp.client.dto.TrainerWorkloadRequest;
import antoniosanp.client.dto.WorkloadActionType;
import antoniosanp.domain.Trainee;
import antoniosanp.domain.Trainer;
import antoniosanp.domain.Training;
import antoniosanp.domain.User;
import antoniosanp.dto.request.ActivationStatusRequest;
import antoniosanp.dto.request.TraineeRegistrationRequest;
import antoniosanp.dto.request.UpdateTraineeRequest;
import antoniosanp.dto.request.UpdateTraineeTrainersRequest;
import antoniosanp.dto.response.RegistrationResponse;
import antoniosanp.dto.response.TraineeProfileResponse;
import antoniosanp.dto.response.TrainerSummaryResponse;
import antoniosanp.dto.response.UpdateTraineeResponse;
import antoniosanp.event.WorkloadEvent;
import antoniosanp.exception.EntityNotFoundException;
import antoniosanp.exception.GlobalExceptionHandler;
import antoniosanp.exception.InvalidStateException;
import antoniosanp.exception.ValidationException;
import antoniosanp.mapper.TraineeMapper;
import antoniosanp.mapper.TrainerMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import antoniosanp.monitoring.metrics.GymMetrics;
import antoniosanp.repository.TraineeRepository;
import antoniosanp.repository.TrainerRepository;
import antoniosanp.repository.UserRepository;
import antoniosanp.util.CredentialsGenerator;
import antoniosanp.validation.EntityValidator;

import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class TraineeService {

    private static final Logger log = LoggerFactory.getLogger(TraineeService.class);

    private final TraineeRepository traineeRepository;
    private final TrainerRepository trainerRepository;
    private final UserRepository userRepository;
    private final TraineeMapper traineeMapper;
    private final TrainerMapper trainerMapper;
    private final CredentialsGenerator credentialsGenerator;
    private final PasswordEncoder passwordEncoder;
    private final EntityValidator entityValidator;
    private final GymMetrics gymMetrics;
    private final ApplicationEventPublisher eventPublisher;

    public TraineeService(
            TraineeRepository traineeRepository,
            TrainerRepository trainerRepository,
            UserRepository userRepository,
            TraineeMapper traineeMapper,
            TrainerMapper trainerMapper,
            CredentialsGenerator credentialsGenerator,
            PasswordEncoder passwordEncoder,
            EntityValidator entityValidator,
            GymMetrics gymMetrics,
            ApplicationEventPublisher eventPublisher
    ) {
        this.traineeRepository = traineeRepository;
        this.trainerRepository = trainerRepository;
        this.userRepository = userRepository;
        this.traineeMapper = traineeMapper;
        this.trainerMapper = trainerMapper;
        this.credentialsGenerator = credentialsGenerator;
        this.passwordEncoder = passwordEncoder;
        this.entityValidator = entityValidator;
        this.gymMetrics = gymMetrics;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public RegistrationResponse register(TraineeRegistrationRequest request) {
        if (request == null) {
            throw new ValidationException("Trainee registration request cannot be null");
        }

        Trainee trainee = traineeMapper.toEntity(request);
        User user = trainee.getUser();

        String baseUsername = user.getFirstName() + "." + user.getLastName();
        List<String> existingUsernames = userRepository.findUsernamesStartingWith(baseUsername);
        String rawPassword = credentialsGenerator.generatePassword();

        user.setUsername(credentialsGenerator.generateUsername(user.getFirstName(), user.getLastName(), existingUsernames));
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setIsActive(true);

        entityValidator.validate(trainee);

        Trainee saved = traineeRepository.save(trainee);
        gymMetrics.recordTraineeRegistration();
        log.info("Registered Trainee profile: id={}, username={}", saved.getId(), saved.getUser().getUsername());
        return traineeMapper.toRegistrationResponse(saved, rawPassword);
    }

    @Transactional(readOnly = true)
    public TraineeProfileResponse getProfile(String username) {
        Trainee trainee = findTraineeOrThrow(username);
        log.info("Fetched Trainee profile: username={}", username);
        return traineeMapper.toProfileResponse(trainee);
    }

    @Transactional
    public UpdateTraineeResponse updateProfile(String pathUsername, UpdateTraineeRequest request) {
        if (request == null) {
            throw new ValidationException("Update trainee request cannot be null");
        }
        if (!pathUsername.equals(request.username())) {
            throw new ValidationException("Username cannot be changed and must match the path parameter");
        }

        Trainee existing = findTraineeOrThrow(pathUsername);
        User user = existing.getUser();
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setIsActive(request.isActive());
        existing.setDateOfBirth(request.dateOfBirth());
        existing.setAddress(request.address());

        entityValidator.validate(existing);

        Trainee saved = traineeRepository.save(existing);
        log.info("Updated Trainee profile: username={}", pathUsername);
        return traineeMapper.toUpdateResponse(saved);
    }

    @Transactional
    public void deleteProfile(String username) {
        Trainee existing = findTraineeOrThrow(username);
        String transactionId = MDC.get(GlobalExceptionHandler.MDC_TRANSACTION_ID);
        List<WorkloadEvent> deleteEvents = existing.getTrainings().stream()
                .map(training -> toDeleteWorkloadEvent(training, transactionId))
                .toList();

        existing.getTrainers().clear();
        traineeRepository.delete(existing);
        gymMetrics.recordTraineeDeletion();
        deleteEvents.forEach(eventPublisher::publishEvent);
        log.info("Deleted Trainee profile (hard delete with cascade): username={}, cascadeTrainings={}",
                username, deleteEvents.size());
    }

    private WorkloadEvent toDeleteWorkloadEvent(Training training, String transactionId) {
        User trainerUser = training.getTrainer().getUser();
        TrainerWorkloadRequest request = new TrainerWorkloadRequest(
                trainerUser.getUsername(),
                trainerUser.getFirstName(),
                trainerUser.getLastName(),
                trainerUser.getIsActive(),
                training.getTrainingDate(),
                training.getTrainingDuration(),
                WorkloadActionType.DELETE
        );
        return new WorkloadEvent(request, transactionId);
    }

    @Transactional
    public List<TrainerSummaryResponse> updateTrainersList(String pathUsername, UpdateTraineeTrainersRequest request) {
        if (request == null || request.trainerUsernames() == null) {
            throw new ValidationException("Trainers list cannot be null");
        }
        if (request.traineeUsername() != null
                && !request.traineeUsername().isBlank()
                && !pathUsername.equals(request.traineeUsername())) {
            throw new ValidationException("Trainee username in body must match the path parameter");
        }

        Trainee existing = findTraineeOrThrow(pathUsername);
        Set<String> uniqueUsernames = new LinkedHashSet<>(request.trainerUsernames());
        List<Trainer> trainers = uniqueUsernames.isEmpty()
                ? List.of()
                : trainerRepository.findByUsernames(uniqueUsernames);

        if (trainers.size() != uniqueUsernames.size()) {
            Set<String> foundUsernames = trainers.stream()
                    .map(t -> t.getUser().getUsername())
                    .collect(Collectors.toSet());
            List<String> missing = uniqueUsernames.stream()
                    .filter(u -> !foundUsernames.contains(u))
                    .toList();
            throw new EntityNotFoundException("Trainers not found: " + missing);
        }

        existing.getTrainers().clear();
        existing.getTrainers().addAll(trainers);
        Trainee saved = traineeRepository.save(existing);

        log.info("Updated trainers list for Trainee username={}, count={}", pathUsername, trainers.size());
        return saved.getTrainers().stream()
                .sorted(Comparator.comparing(t -> t.getUser().getUsername()))
                .map(trainerMapper::toSummaryResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TrainerSummaryResponse> getUnassignedActiveTrainers(String traineeUsername) {
        findTraineeOrThrow(traineeUsername);
        List<Trainer> unassigned = trainerRepository.findUnassignedActiveByTraineeUsername(traineeUsername);
        log.info("Fetched {} unassigned active trainers for Trainee username={}", unassigned.size(), traineeUsername);
        return unassigned.stream()
                .map(trainerMapper::toSummaryResponse)
                .toList();
    }

    @Transactional
    public void updateActivationStatus(String username, ActivationStatusRequest request) {
        if (request == null || request.isActive() == null) {
            throw new ValidationException("Active status is required");
        }

        Trainee existing = findTraineeOrThrow(username);
        boolean targetActive = request.isActive();
        boolean currentActive = Boolean.TRUE.equals(existing.getUser().getIsActive());

        if (targetActive == currentActive) {
            throw new InvalidStateException(
                    "Trainee is already " + (currentActive ? "active" : "inactive") + ": " + username
            );
        }

        existing.getUser().setIsActive(targetActive);
        traineeRepository.save(existing);
        log.info("{} Trainee profile: username={}", targetActive ? "Activated" : "Deactivated", username);
    }

    private Trainee findTraineeOrThrow(String username) {
        return traineeRepository.findByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("Trainee not found: " + username));
    }
}
