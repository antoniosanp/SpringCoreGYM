package service;

import dao.TrainingDao;
import domain.Training;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class TrainingService {

    private static final Logger log = LoggerFactory.getLogger(TrainingService.class);

    private TrainingDao trainingDao;

    @Autowired
    public void setTrainingDao(TrainingDao trainingDao) {
        this.trainingDao = trainingDao;
    }

    public Training create(Training training) {
        if (training == null) {
            throw new IllegalArgumentException("Training cannot be null");
        }
        Training saved = trainingDao.save(training);
        log.info("Created Training profile: id={}, name={}", saved.getId(), saved.getName());
        return saved;
    }

    public Optional<Training> selectById(Long id) {
        log.info("Selecting Training profile with id={}", id);
        return trainingDao.findById(id);
    }

    public List<Training> selectAll() {
        log.info("Selecting all Training profiles");
        return trainingDao.findAll();
    }
}
