package mapper;

import domain.Trainee;
import domain.Trainer;
import domain.Training;
import domain.User;
import dto.request.AddTrainingRequest;
import dto.response.TraineeTrainingResponse;
import dto.response.TrainerTrainingResponse;
import org.springframework.stereotype.Component;

@Component
public class TrainingMapper {

    public Training toEntity(AddTrainingRequest request, Trainee trainee, Trainer trainer) {
        return new Training(
                null,
                trainee,
                trainer,
                request.trainingName().trim(),
                trainer.getSpecialization(),
                request.trainingDate(),
                request.trainingDuration()
        );
    }

    public TraineeTrainingResponse toTraineeTrainingResponse(Training training) {
        User trainerUser = training.getTrainer().getUser();
        return new TraineeTrainingResponse(
                training.getTrainingName(),
                training.getTrainingDate(),
                training.getTrainingType().getTrainingTypeName(),
                training.getTrainingDuration(),
                formatFullName(trainerUser)
        );
    }

    public TrainerTrainingResponse toTrainerTrainingResponse(Training training) {
        User traineeUser = training.getTrainee().getUser();
        return new TrainerTrainingResponse(
                training.getTrainingName(),
                training.getTrainingDate(),
                training.getTrainingType().getTrainingTypeName(),
                training.getTrainingDuration(),
                formatFullName(traineeUser)
        );
    }

    private String formatFullName(User user) {
        return user.getFirstName() + " " + user.getLastName();
    }
}
