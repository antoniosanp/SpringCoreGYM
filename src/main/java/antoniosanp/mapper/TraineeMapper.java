package antoniosanp.mapper;

import antoniosanp.domain.Trainee;
import antoniosanp.domain.Trainer;
import antoniosanp.domain.User;
import antoniosanp.dto.request.TraineeRegistrationRequest;
import antoniosanp.dto.response.RegistrationResponse;
import antoniosanp.dto.response.TraineeProfileResponse;
import antoniosanp.dto.response.TraineeSummaryResponse;
import antoniosanp.dto.response.TrainerSummaryResponse;
import antoniosanp.dto.response.UpdateTraineeResponse;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

@Component
public class TraineeMapper {

    public Trainee toEntity(TraineeRegistrationRequest request) {
        User user = new User(
                null,
                request.firstName().trim(),
                request.lastName().trim(),
                null,
                null,
                true
        );
        return new Trainee(null, request.dateOfBirth(), request.address(), user);
    }

    public RegistrationResponse toRegistrationResponse(Trainee trainee) {
        return new RegistrationResponse(
                trainee.getUser().getUsername(),
                trainee.getUser().getPassword()
        );
    }

    public TraineeProfileResponse toProfileResponse(Trainee trainee) {
        User user = trainee.getUser();
        return new TraineeProfileResponse(
                user.getFirstName(),
                user.getLastName(),
                trainee.getDateOfBirth(),
                trainee.getAddress(),
                user.getIsActive(),
                mapTrainers(trainee)
        );
    }

    public UpdateTraineeResponse toUpdateResponse(Trainee trainee) {
        User user = trainee.getUser();
        return new UpdateTraineeResponse(
                user.getUsername(),
                user.getFirstName(),
                user.getLastName(),
                trainee.getDateOfBirth(),
                trainee.getAddress(),
                user.getIsActive(),
                mapTrainers(trainee)
        );
    }

    public TraineeSummaryResponse toSummaryResponse(Trainee trainee) {
        User user = trainee.getUser();
        return new TraineeSummaryResponse(
                user.getUsername(),
                user.getFirstName(),
                user.getLastName()
        );
    }

    private List<TrainerSummaryResponse> mapTrainers(Trainee trainee) {
        return trainee.getTrainers().stream()
                .sorted(Comparator.comparing(t -> t.getUser().getUsername()))
                .map(this::toTrainerSummary)
                .toList();
    }

    private TrainerSummaryResponse toTrainerSummary(Trainer trainer) {
        return new TrainerSummaryResponse(
                trainer.getUser().getUsername(),
                trainer.getUser().getFirstName(),
                trainer.getUser().getLastName(),
                trainer.getSpecialization().getTrainingTypeName()
        );
    }
}
