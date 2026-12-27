package antoniosanp.mapper;

import antoniosanp.domain.Trainee;
import antoniosanp.domain.Trainer;
import antoniosanp.domain.Training;
import antoniosanp.domain.User;
import antoniosanp.dto.request.AddTrainingRequest;
import antoniosanp.dto.response.TraineeTrainingResponse;
import antoniosanp.dto.response.TrainerTrainingResponse;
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
