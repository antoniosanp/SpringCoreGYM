package service;

import dao.TraineeDao;
import dao.TrainerDao;
import domain.Trainee;
import domain.Trainer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import util.CredentialsGenerator;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
public class TraineeService {

    private static final Logger log = LoggerFactory.getLogger(TraineeService.class);

    private TraineeDao traineeDao;
    private TrainerDao trainerDao;
    private CredentialsGenerator credentialsGenerator;

    @Autowired
    public void setTraineeDao(TraineeDao traineeDao) {
        this.traineeDao = traineeDao;
    }

    @Autowired
    public void setTrainerDao(TrainerDao trainerDao) {
        this.trainerDao = trainerDao;
    }

    @Autowired
    public void setCredentialsGenerator(CredentialsGenerator credentialsGenerator) {
        this.credentialsGenerator = credentialsGenerator;
    }

    // Collects all existing usernames across both trainees and trainers to prevent collisions
    private Set<String> collectAllExistingUsernames() {
        Set<String> usernames = new HashSet<>();
        for (Trainee trainee : traineeDao.findAll()) {
            if (trainee.getUserName() != null) {
                usernames.add(trainee.getUserName());
            }
        }
        if (trainerDao != null) {
            for (Trainer trainer : trainerDao.findAll()) {
                if (trainer.getUserName() != null) {
                    usernames.add(trainer.getUserName());
                }
            }
        }
        return usernames;
    }

    public Trainee create(Trainee trainee) {
        if (trainee == null) {
            throw new IllegalArgumentException("Trainee cannot be null");
        }
        String username = credentialsGenerator.generateUsername(
                trainee.getFirstName(),
                trainee.getLastName(),
                collectAllExistingUsernames()
        );
        String password = credentialsGenerator.generatePassword();

        trainee.setUserName(username);
        trainee.setPassword(password);
        if (trainee.getActive() == null) {
            trainee.setActive(true);
        }

        Trainee saved = traineeDao.save(trainee);
        log.info("Created Trainee profile: id={}, userName={}", saved.getId(), saved.getUserName());
        return saved;
    }

    public Trainee update(Trainee trainee) {
        if (trainee == null || trainee.getId() == null) {
            throw new IllegalArgumentException("Trainee and Trainee ID cannot be null for update");
        }
        Trainee updated = traineeDao.save(trainee);
        log.info("Updated Trainee profile: id={}, userName={}", updated.getId(), updated.getUserName());
        return updated;
    }

    public boolean delete(Long id) {
        boolean deleted = traineeDao.delete(id);
        log.info("Deleted Trainee profile with id={}, success={}", id, deleted);
        return deleted;
    }

    public Optional<Trainee> selectById(Long id) {
        log.info("Selecting Trainee profile with id={}", id);
        return traineeDao.findById(id);
    }

    public List<Trainee> selectAll() {
        log.info("Selecting all Trainee profiles");
        return traineeDao.findAll();
    }
}
