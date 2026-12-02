package service;

import dao.TrainerDao;
import dao.TrainingTypeDao;
import dao.UserDao;
import domain.Trainer;
import domain.TrainingType;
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

import java.util.List;

@Service
public class TrainerService {

    private static final Logger log = LoggerFactory.getLogger(TrainerService.class);

    private TrainerDao trainerDao;
    private TrainingTypeDao trainingTypeDao;
    private UserDao userDao;
    private AuthService authService;
    private CredentialsGenerator credentialsGenerator;
    private EntityValidator entityValidator;

    @Autowired
    public void setTrainerDao(TrainerDao trainerDao) {
        this.trainerDao = trainerDao;
    }

    @Autowired
    public void setTrainingTypeDao(TrainingTypeDao trainingTypeDao) {
        this.trainingTypeDao = trainingTypeDao;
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
    public Trainer create(Trainer trainer, String specializationName) {
        if (trainer == null || trainer.getUser() == null) {
            throw new ValidationException("Trainer and associated User cannot be null");
        }

        User user = trainer.getUser();
        if (user.getFirstName() == null || user.getFirstName().isBlank()
                || user.getLastName() == null || user.getLastName().isBlank()) {
            throw new ValidationException("First name and last name are required");
        }
        if (specializationName == null || specializationName.isBlank()) {
            throw new ValidationException("Specialization name is required");
        }

        TrainingType specialization = trainingTypeDao.findByName(specializationName)
                .orElseThrow(() -> new EntityNotFoundException("TrainingType not found: " + specializationName));

        String baseUsername = user.getFirstName().trim() + "." + user.getLastName().trim();
        List<String> existingUsernames = userDao.findUsernamesStartingWith(baseUsername);

        user.setUsername(credentialsGenerator.generateUsername(user.getFirstName(), user.getLastName(), existingUsernames));
        user.setPassword(credentialsGenerator.generatePassword());
        if (user.getIsActive() == null) {
            user.setIsActive(true);
        }
        trainer.setSpecialization(specialization);

        entityValidator.validate(trainer);

        Trainer saved = trainerDao.save(trainer);
        log.info("Created Trainer profile: id={}, username={}, specialization={}",
                saved.getId(), saved.getUser().getUsername(), specialization.getTrainingTypeName());
        return saved;
    }

    @Transactional(readOnly = true)
    public boolean matchCredentials(String username, String password) {
        return authService.matchTrainerCredentials(username, password);
    }

    @Transactional(readOnly = true)
    public Trainer selectByUsername(String username, String password) {
        authService.authenticateTrainer(username, password);
        log.info("Selecting Trainer profile by username={}", username);
        return trainerDao.findByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("Trainer not found: " + username));
    }

    @Transactional
    public void changePassword(String username, String oldPassword, String newPassword) {
        authService.authenticateTrainer(username, oldPassword);
        if (newPassword == null || newPassword.isBlank()) {
            throw new ValidationException("New password cannot be null or blank");
        }

        Trainer trainer = trainerDao.findByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("Trainer not found: " + username));
        trainer.getUser().setPassword(newPassword);
        entityValidator.validate(trainer);

        trainerDao.save(trainer);
        log.info("Changed password for Trainer username={}", username);
    }

    @Transactional
    public Trainer update(String username, String password, Trainer updatedData, String specializationName) {
        authService.authenticateTrainer(username, password);
        if (updatedData == null || updatedData.getUser() == null) {
            throw new ValidationException("Updated Trainer and User data cannot be null");
        }

        Trainer existing = trainerDao.findByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("Trainer not found: " + username));

        User existingUser = existing.getUser();
        User updatedUser = updatedData.getUser();

        existingUser.setFirstName(updatedUser.getFirstName());
        existingUser.setLastName(updatedUser.getLastName());
        existingUser.setIsActive(updatedUser.getIsActive());

        if (specializationName != null) {
            if (specializationName.isBlank()) {
                throw new ValidationException("Specialization name cannot be blank");
            }
            TrainingType specialization = trainingTypeDao.findByName(specializationName)
                    .orElseThrow(() -> new EntityNotFoundException("TrainingType not found: " + specializationName));
            existing.setSpecialization(specialization);
        }

        entityValidator.validate(existing);

        Trainer saved = trainerDao.save(existing);
        log.info("Updated Trainer profile: id={}, username={}", saved.getId(), username);
        return saved;
    }

    @Transactional
    public Trainer activate(String username, String password) {
        authService.authenticateTrainer(username, password);
        Trainer existing = trainerDao.findByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("Trainer not found: " + username));

        if (Boolean.TRUE.equals(existing.getUser().getIsActive())) {
            throw new InvalidStateException("Trainer is already active: " + username);
        }

        existing.getUser().setIsActive(true);
        Trainer saved = trainerDao.save(existing);
        log.info("Activated Trainer profile: username={}", username);
        return saved;
    }

    @Transactional
    public Trainer deactivate(String username, String password) {
        authService.authenticateTrainer(username, password);
        Trainer existing = trainerDao.findByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("Trainer not found: " + username));

        if (Boolean.FALSE.equals(existing.getUser().getIsActive())) {
            throw new InvalidStateException("Trainer is already inactive: " + username);
        }

        existing.getUser().setIsActive(false);
        Trainer saved = trainerDao.save(existing);
        log.info("Deactivated Trainer profile: username={}", username);
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Trainer> getUnassignedTrainers(String traineeUsername, String traineePassword) {
        authService.authenticateTrainee(traineeUsername, traineePassword);
        log.info("Fetching unassigned active trainers for Trainee username={}", traineeUsername);
        return trainerDao.findUnassignedByTraineeUsername(traineeUsername);
    }
}
