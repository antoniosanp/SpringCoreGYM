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
public class TrainerService {

    private static final Logger log = LoggerFactory.getLogger(TrainerService.class);

    private TrainerDao trainerDao;
    private TraineeDao traineeDao;
    private CredentialsGenerator credentialsGenerator;

    @Autowired
    public void setTrainerDao(TrainerDao trainerDao) {
        this.trainerDao = trainerDao;
    }

    @Autowired
    public void setTraineeDao(TraineeDao traineeDao) {
        this.traineeDao = traineeDao;
    }

    @Autowired
    public void setCredentialsGenerator(CredentialsGenerator credentialsGenerator) {
        this.credentialsGenerator = credentialsGenerator;
    }

    // Collects all existing usernames across both trainers and trainees to prevent collisions
    private Set<String> collectAllExistingUsernames() {
        Set<String> usernames = new HashSet<>();
        for (Trainer trainer : trainerDao.findAll()) {
            if (trainer.getUserName() != null) {
                usernames.add(trainer.getUserName());
            }
        }
        if (traineeDao != null) {
            for (Trainee trainee : traineeDao.findAll()) {
                if (trainee.getUserName() != null) {
                    usernames.add(trainee.getUserName());
                }
            }
        }
        return usernames;
    }

    public Trainer create(Trainer trainer) {
        if (trainer == null) {
            throw new IllegalArgumentException("Trainer cannot be null");
        }
        String username = credentialsGenerator.generateUsername(
                trainer.getFirstName(),
                trainer.getLastName(),
                collectAllExistingUsernames()
        );
        String password = credentialsGenerator.generatePassword();

        trainer.setUserName(username);
        trainer.setPassword(password);
        if (trainer.getActive() == null) {
            trainer.setActive(true);
        }

        Trainer saved = trainerDao.save(trainer);
        log.info("Created Trainer profile: id={}, userName={}", saved.getId(), saved.getUserName());
        return saved;
    }

    public Trainer update(Trainer trainer) {
        if (trainer == null || trainer.getId() == null) {
            throw new IllegalArgumentException("Trainer and Trainer ID cannot be null for update");
        }
        Trainer updated = trainerDao.save(trainer);
        log.info("Updated Trainer profile: id={}, userName={}", updated.getId(), updated.getUserName());
        return updated;
    }

    public Optional<Trainer> selectById(Long id) {
        log.info("Selecting Trainer profile with id={}", id);
        return trainerDao.findById(id);
    }

    public List<Trainer> selectAll() {
        log.info("Selecting all Trainer profiles");
        return trainerDao.findAll();
    }
}
