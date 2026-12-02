package service;

import dao.TraineeDao;
import dao.TrainerDao;
import dao.UserDao;
import domain.Trainee;
import domain.Trainer;
import domain.User;
import exception.EntityNotFoundException;
import exception.InvalidStateException;
import exception.ValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import util.CredentialsGenerator;
import validation.EntityValidator;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class TraineeService {

    private static final Logger log = LoggerFactory.getLogger(TraineeService.class);

    private TraineeDao traineeDao;
    private TrainerDao trainerDao;
    private UserDao userDao;
    private AuthService authService;
    private CredentialsGenerator credentialsGenerator;
    private EntityValidator entityValidator;

    @Autowired
    public void setTraineeDao(TraineeDao traineeDao) {
        this.traineeDao = traineeDao;
    }

    @Autowired
    public void setTrainerDao(TrainerDao trainerDao) {
        this.trainerDao = trainerDao;
    }

    @Autowired
    public void setUserDao(UserDao userDao) {
        this.userDao = userDao;
    }

    @Autowired
    public void setAuthService(AuthService authService) {
        this.authService = authService;
    }

    @Autowired
    public void setCredentialsGenerator(CredentialsGenerator credentialsGenerator) {
        this.credentialsGenerator = credentialsGenerator;
    }

    @Autowired
    public void setEntityValidator(EntityValidator entityValidator) {
        this.entityValidator = entityValidator;
    }

    @Transactional
    public Trainee create(Trainee trainee) {
        if (trainee == null || trainee.getUser() == null) {
            throw new ValidationException("Trainee and associated User cannot be null");
        }

        User user = trainee.getUser();
        if (user.getFirstName() == null || user.getFirstName().isBlank()
                || user.getLastName() == null || user.getLastName().isBlank()) {
            throw new ValidationException("First name and last name are required");
        }

        String baseUsername = user.getFirstName().trim() + "." + user.getLastName().trim();
        List<String> existingUsernames = userDao.findUsernamesStartingWith(baseUsername);

        user.setUsername(credentialsGenerator.generateUsername(user.getFirstName(), user.getLastName(), existingUsernames));
        user.setPassword(credentialsGenerator.generatePassword());
        if (user.getIsActive() == null) {
            user.setIsActive(true);
        }

        entityValidator.validate(trainee);

        Trainee saved = traineeDao.save(trainee);
        log.info("Created Trainee profile: id={}, username={}", saved.getId(), saved.getUser().getUsername());
        return saved;
    }

    @Transactional(readOnly = true)
    public boolean matchCredentials(String username, String password) {
        return authService.matchTraineeCredentials(username, password);
    }

    @Transactional(readOnly = true)
    public Trainee selectByUsername(String username, String password) {
        authService.authenticateTrainee(username, password);
        log.info("Selecting Trainee profile by username={}", username);
        return traineeDao.findByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("Trainee not found: " + username));
    }

    @Transactional
    public void changePassword(String username, String oldPassword, String newPassword) {
        authService.authenticateTrainee(username, oldPassword);
        if (newPassword == null || newPassword.isBlank()) {
            throw new ValidationException("New password cannot be null or blank");
        }

        Trainee trainee = traineeDao.findByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("Trainee not found: " + username));
        trainee.getUser().setPassword(newPassword);
        entityValidator.validate(trainee);

        traineeDao.save(trainee);
        log.info("Changed password for Trainee username={}", username);
    }

    @Transactional
    public Trainee update(String username, String password, Trainee updatedData) {
        authService.authenticateTrainee(username, password);
        if (updatedData == null || updatedData.getUser() == null) {
            throw new ValidationException("Updated Trainee and User data cannot be null");
        }

        Trainee existing = traineeDao.findByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("Trainee not found: " + username));

        User existingUser = existing.getUser();
        User updatedUser = updatedData.getUser();

        existingUser.setFirstName(updatedUser.getFirstName());
        existingUser.setLastName(updatedUser.getLastName());
        existingUser.setIsActive(updatedUser.getIsActive());
        existing.setDateOfBirth(updatedData.getDateOfBirth());
        existing.setAddress(updatedData.getAddress());

        entityValidator.validate(existing);

        Trainee saved = traineeDao.save(existing);
        log.info("Updated Trainee profile: id={}, username={}", saved.getId(), username);
        return saved;
    }

    @Transactional
    public Trainee activate(String username, String password) {
        authService.authenticateTrainee(username, password);
        Trainee existing = traineeDao.findByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("Trainee not found: " + username));

        if (Boolean.TRUE.equals(existing.getUser().getIsActive())) {
            throw new InvalidStateException("Trainee is already active: " + username);
        }

        existing.getUser().setIsActive(true);
        Trainee saved = traineeDao.save(existing);
        log.info("Activated Trainee profile: username={}", username);
        return saved;
    }

    @Transactional
    public Trainee deactivate(String username, String password) {
        authService.authenticateTrainee(username, password);
        Trainee existing = traineeDao.findByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("Trainee not found: " + username));

        if (Boolean.FALSE.equals(existing.getUser().getIsActive())) {
            throw new InvalidStateException("Trainee is already inactive: " + username);
        }

        existing.getUser().setIsActive(false);
        Trainee saved = traineeDao.save(existing);
        log.info("Deactivated Trainee profile: username={}", username);
        return saved;
    }

    @Transactional
    public void deleteByUsername(String username, String password) {
        authService.authenticateTrainee(username, password);
        Trainee existing = traineeDao.findByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("Trainee not found: " + username));

        existing.getTrainers().clear();
        traineeDao.delete(existing);
        log.info("Deleted Trainee profile (hard delete with cascade): username={}", username);
    }

    @Transactional
    public Trainee updateTrainersList(String username, String password, List<String> trainerUsernames) {
        authService.authenticateTrainee(username, password);
        if (trainerUsernames == null) {
            throw new ValidationException("Trainer usernames list cannot be null");
        }

        Trainee existing = traineeDao.findByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("Trainee not found: " + username));

        Set<String> uniqueUsernames = new LinkedHashSet<>(trainerUsernames);
        List<Trainer> trainers = trainerDao.findByUsernames(uniqueUsernames);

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

        Trainee saved = traineeDao.save(existing);
        log.info("Updated trainers list for Trainee username={}, count={}", username, trainers.size());
        return saved;
    }
}
