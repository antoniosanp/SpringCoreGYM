package facade;

import domain.Trainee;
import domain.Trainer;
import domain.Training;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import service.TraineeService;
import service.TrainerService;
import service.TrainingService;

import java.time.LocalDate;
import java.util.List;

@Component
public class GymFacade {

    private static final Logger log = LoggerFactory.getLogger(GymFacade.class);

    private final TraineeService traineeService;
    private final TrainerService trainerService;
    private final TrainingService trainingService;

    @Autowired
    public GymFacade(TraineeService traineeService,
                     TrainerService trainerService,
                     TrainingService trainingService) {
        this.traineeService = traineeService;
        this.trainerService = trainerService;
        this.trainingService = trainingService;
    }

    // 1. Create Trainer profile
    public Trainer createTrainer(Trainer trainer, String specializationName) {
        log.debug("Facade: createTrainer specialization={}", specializationName);
        return trainerService.create(trainer, specializationName);
    }

    // 2. Create Trainee profile
    public Trainee createTrainee(Trainee trainee) {
        log.debug("Facade: createTrainee");
        return traineeService.create(trainee);
    }

    // 3. Trainee username and password matching
    public boolean matchTraineeCredentials(String username, String password) {
        log.debug("Facade: matchTraineeCredentials username={}", username);
        return traineeService.matchCredentials(username, password);
    }

    // 4. Trainer username and password matching
    public boolean matchTrainerCredentials(String username, String password) {
        log.debug("Facade: matchTrainerCredentials username={}", username);
        return trainerService.matchCredentials(username, password);
    }

    // 5. Select Trainer profile by username
    public Trainer selectTrainerByUsername(String username, String password) {
        log.debug("Facade: selectTrainerByUsername username={}", username);
        return trainerService.selectByUsername(username, password);
    }

    // 6. Select Trainee profile by username
    public Trainee selectTraineeByUsername(String username, String password) {
        log.debug("Facade: selectTraineeByUsername username={}", username);
        return traineeService.selectByUsername(username, password);
    }

    // 7. Trainee password change
    public void changeTraineePassword(String username, String oldPassword, String newPassword) {
        log.debug("Facade: changeTraineePassword username={}", username);
        traineeService.changePassword(username, oldPassword, newPassword);
    }

    // 8. Trainer password change
    public void changeTrainerPassword(String username, String oldPassword, String newPassword) {
        log.debug("Facade: changeTrainerPassword username={}", username);
        trainerService.changePassword(username, oldPassword, newPassword);
    }

    // 9. Update trainer profile
    public Trainer updateTrainer(String username, String password, Trainer updatedData, String specializationName) {
        log.debug("Facade: updateTrainer username={}", username);
        return trainerService.update(username, password, updatedData, specializationName);
    }

    // 10. Update trainee profile
    public Trainee updateTrainee(String username, String password, Trainee updatedData) {
        log.debug("Facade: updateTrainee username={}", username);
        return traineeService.update(username, password, updatedData);
    }

    // 11. Activate/De-activate trainee
    public Trainee activateTrainee(String username, String password) {
        log.debug("Facade: activateTrainee username={}", username);
        return traineeService.activate(username, password);
    }

    public Trainee deactivateTrainee(String username, String password) {
        log.debug("Facade: deactivateTrainee username={}", username);
        return traineeService.deactivate(username, password);
    }

    // 12. Activate/De-activate trainer
    public Trainer activateTrainer(String username, String password) {
        log.debug("Facade: activateTrainer username={}", username);
        return trainerService.activate(username, password);
    }

    public Trainer deactivateTrainer(String username, String password) {
        log.debug("Facade: deactivateTrainer username={}", username);
        return trainerService.deactivate(username, password);
    }

    // 13. Delete trainee profile by username
    public void deleteTraineeByUsername(String username, String password) {
        log.debug("Facade: deleteTraineeByUsername username={}", username);
        traineeService.deleteByUsername(username, password);
    }

    // 14. Get Trainee Trainings List by username and criteria
    public List<Training> getTraineeTrainings(
            String traineeUsername,
            String traineePassword,
            LocalDate fromDate,
            LocalDate toDate,
            String trainerName,
            String trainingTypeName
    ) {
        log.debug("Facade: getTraineeTrainings username={}", traineeUsername);
        return trainingService.getTraineeTrainings(
                traineeUsername, traineePassword, fromDate, toDate, trainerName, trainingTypeName
        );
    }

    // 15. Get Trainer Trainings List by username and criteria
    public List<Training> getTrainerTrainings(
            String trainerUsername,
            String trainerPassword,
            LocalDate fromDate,
            LocalDate toDate,
            String traineeName
    ) {
        log.debug("Facade: getTrainerTrainings username={}", trainerUsername);
        return trainingService.getTrainerTrainings(
                trainerUsername, trainerPassword, fromDate, toDate, traineeName
        );
    }

    // 16. Add training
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
        log.debug("Facade: addTraining name={}, trainee={}, trainer={}",
                trainingName, traineeUsername, trainerUsername);
        return trainingService.addTraining(
                authUsername, authPassword, traineeUsername, trainerUsername,
                trainingName, trainingTypeName, trainingDate, trainingDuration
        );
    }

    // 17. Get trainers list not assigned to trainee
    public List<Trainer> getUnassignedTrainers(String traineeUsername, String traineePassword) {
        log.debug("Facade: getUnassignedTrainers traineeUsername={}", traineeUsername);
        return trainerService.getUnassignedTrainers(traineeUsername, traineePassword);
    }

    // 18. Update Trainee's trainers list
    public Trainee updateTraineeTrainersList(String username, String password, List<String> trainerUsernames) {
        log.debug("Facade: updateTraineeTrainersList username={}", username);
        return traineeService.updateTrainersList(username, password, trainerUsernames);
    }
}
