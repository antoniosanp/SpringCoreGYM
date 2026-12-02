package facade;

import domain.Trainee;
import domain.Trainer;
import domain.Training;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import service.TraineeService;
import service.TrainerService;
import service.TrainingService;

import java.util.List;
import java.util.Optional;

@Component
public class GymFacade {

    private final TraineeService traineeService;
    private final TrainerService trainerService;
    private final TrainingService trainingService;

    // Constructor-based dependency injection for services as required by Note 4
    @Autowired
    public GymFacade(TraineeService traineeService,
                     TrainerService trainerService,
                     TrainingService trainingService) {
        this.traineeService = traineeService;
        this.trainerService = trainerService;
        this.trainingService = trainingService;
    }

    // Trainee operations
    public Trainee createTrainee(Trainee trainee) {
        return traineeService.create(trainee);
    }

    public Trainee updateTrainee(Trainee trainee) {
        return traineeService.update(trainee);
    }

    public boolean deleteTrainee(Long id) {
        return traineeService.delete(id);
    }

    public Optional<Trainee> selectTraineeById(Long id) {
        return traineeService.selectById(id);
    }

    public List<Trainee> selectAllTrainees() {
        return traineeService.selectAll();
    }

    // Trainer operations
    public Trainer createTrainer(Trainer trainer) {
        return trainerService.create(trainer);
    }

    public Trainer updateTrainer(Trainer trainer) {
        return trainerService.update(trainer);
    }

    public Optional<Trainer> selectTrainerById(Long id) {
        return trainerService.selectById(id);
    }

    public List<Trainer> selectAllTrainers() {
        return trainerService.selectAll();
    }

    // Training operations
    public Training createTraining(Training training) {
        return trainingService.create(training);
    }

    public Optional<Training> selectTrainingById(Long id) {
        return trainingService.selectById(id);
    }

    public List<Training> selectAllTrainings() {
        return trainingService.selectAll();
    }
}
