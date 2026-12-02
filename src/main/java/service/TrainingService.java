package service;

import dao.TraineeDao;
import dao.TrainerDao;
import dao.TrainingDao;
import dao.TrainingTypeDao;
import domain.Trainee;
import domain.Trainer;
import domain.Training;
import domain.TrainingType;
import exception.EntityNotFoundException;
import exception.ValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import validation.EntityValidator;

import java.time.LocalDate;
import java.util.List;

@Service
public class TrainingService {

    private static final Logger log = LoggerFactory.getLogger(TrainingService.class);

    private TrainingDao trainingDao;
    private TraineeDao traineeDao;
    private TrainerDao trainerDao;
    private TrainingTypeDao trainingTypeDao;
    private AuthService authService;
    private EntityValidator entityValidator;

    @Autowired
    public void setTrainingDao(TrainingDao trainingDao) {
        this.trainingDao = trainingDao;
    }

    @Autowired
    public void setTraineeDao(TraineeDao traineeDao) {
        this.traineeDao = traineeDao;
    }

    @Autowired
    public void setTrainerDao(TrainerDao trainerDao) {
        this.trainerDao = trainerDao;
    }

    @Autowired
    public void setTrainingTypeDao(TrainingTypeDao trainingTypeDao) {
        this.trainingTypeDao = trainingTypeDao;
    }

    @Autowired
    public void setAuthService(AuthService authService) {
        this.authService = authService;
    }

    @Autowired
    public void setEntityValidator(EntityValidator entityValidator) {
        this.entityValidator = entityValidator;
    }

    @Transactional
    public Training addTraining(
            String authUsername,
            String authPassword,
            String traineeUsername,
            String trainerUsername,
            String trainingName,
            String trainingTypeName,
            LocalDate trainingDate,
            Integer trainingDuration
    ) {
        authService.authenticateUser(authUsername, authPassword);

        if (traineeUsername == null || traineeUsername.isBlank()) {
            throw new ValidationException("Trainee username is required");
        }
        if (trainerUsername == null || trainerUsername.isBlank()) {
            throw new ValidationException("Trainer username is required");
        }
        if (trainingTypeName == null || trainingTypeName.isBlank()) {
            throw new ValidationException("Training type name is required");
        }

        Trainee trainee = traineeDao.findByUsername(traineeUsername)
                .orElseThrow(() -> new EntityNotFoundException("Trainee not found: " + traineeUsername));
        Trainer trainer = trainerDao.findByUsername(trainerUsername)
                .orElseThrow(() -> new EntityNotFoundException("Trainer not found: " + trainerUsername));
        TrainingType trainingType = trainingTypeDao.findByName(trainingTypeName)
                .orElseThrow(() -> new EntityNotFoundException("TrainingType not found: " + trainingTypeName));

        Training training = new Training(null, trainee, trainer, trainingName, trainingType, trainingDate, trainingDuration);
        entityValidator.validate(training);

        Training saved = trainingDao.save(training);
        if (!trainee.getTrainers().contains(trainer)) {
            trainee.getTrainers().add(trainer);
            traineeDao.save(trainee);
        }

        log.info("Added Training: id={}, name={}, trainee={}, trainer={}",
                saved.getId(), saved.getTrainingName(), traineeUsername, trainerUsername);
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Training> getTraineeTrainings(
            String traineeUsername,
            String traineePassword,
            LocalDate fromDate,
            LocalDate toDate,
            String trainerName,
            String trainingTypeName
    ) {
        authService.authenticateTrainee(traineeUsername, traineePassword);
        log.info("Fetching trainings for Trainee username={}", traineeUsername);
        return trainingDao.findByTraineeUsernameAndCriteria(
                traineeUsername, fromDate, toDate, trainerName, trainingTypeName
        );
    }

    @Transactional(readOnly = true)
    public List<Training> getTrainerTrainings(
            String trainerUsername,
            String trainerPassword,
            LocalDate fromDate,
            LocalDate toDate,
            String traineeName
    ) {
        authService.authenticateTrainer(trainerUsername, trainerPassword);
        log.info("Fetching trainings for Trainer username={}", trainerUsername);
        return trainingDao.findByTrainerUsernameAndCriteria(
                trainerUsername, fromDate, toDate, traineeName
        );
    }
}
