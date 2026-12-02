package service;

import dao.TraineeDao;
import dao.TrainerDao;
import dao.UserDao;
import exception.AuthenticationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private TraineeDao traineeDao;
    private TrainerDao trainerDao;
    private UserDao userDao;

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

    @Transactional(readOnly = true)
    public boolean matchTraineeCredentials(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            return false;
        }
        return traineeDao.findByUsername(username)
                .map(trainee -> trainee.getUser() != null && password.equals(trainee.getUser().getPassword()))
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean matchTrainerCredentials(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            return false;
        }
        return trainerDao.findByUsername(username)
                .map(trainer -> trainer.getUser() != null && password.equals(trainer.getUser().getPassword()))
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public void authenticateTrainee(String username, String password) {
        if (!matchTraineeCredentials(username, password)) {
            log.warn("Trainee authentication failed for username={}", username);
            throw new AuthenticationException("Invalid trainee credentials for username: " + username);
        }
    }

    @Transactional(readOnly = true)
    public void authenticateTrainer(String username, String password) {
        if (!matchTrainerCredentials(username, password)) {
            log.warn("Trainer authentication failed for username={}", username);
            throw new AuthenticationException("Invalid trainer credentials for username: " + username);
        }
    }

    @Transactional(readOnly = true)
    public void authenticateUser(String username, String password) {
        boolean matched = username != null && !username.isBlank()
                && password != null && !password.isBlank()
                && userDao.findByUsername(username)
                .map(user -> password.equals(user.getPassword()))
                .orElse(false);

        if (!matched) {
            log.warn("User authentication failed for username={}", username);
            throw new AuthenticationException("Invalid credentials for username: " + username);
        }
    }
}
