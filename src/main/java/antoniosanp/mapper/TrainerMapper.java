package antoniosanp.mapper;

import antoniosanp.domain.Trainee;
import antoniosanp.domain.Trainer;
import antoniosanp.domain.TrainingType;
import antoniosanp.domain.User;
import antoniosanp.dto.request.TrainerRegistrationRequest;
import antoniosanp.dto.response.RegistrationResponse;
import antoniosanp.dto.response.TraineeSummaryResponse;
import antoniosanp.dto.response.TrainerProfileResponse;
import antoniosanp.dto.response.TrainerSummaryResponse;
import antoniosanp.dto.response.UpdateTrainerResponse;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

@Component
public class TrainerMapper {

    public Trainer toEntity(TrainerRegistrationRequest request, TrainingType specialization) {
        User user = new User(
                null,
                request.firstName().trim(),
                request.lastName().trim(),
                null,
                null,
                true
        );
        return new Trainer(null, specialization, user);
    }

    public RegistrationResponse toRegistrationResponse(Trainer trainer) {
        return new RegistrationResponse(
                trainer.getUser().getUsername(),
                trainer.getUser().getPassword()
        );
    }

    public TrainerProfileResponse toProfileResponse(Trainer trainer) {
        User user = trainer.getUser();
        return new TrainerProfileResponse(
                user.getFirstName(),
                user.getLastName(),
                trainer.getSpecialization().getTrainingTypeName(),
                user.getIsActive(),
                mapTrainees(trainer)
        );
    }

    public UpdateTrainerResponse toUpdateResponse(Trainer trainer) {
        User user = trainer.getUser();
        return new UpdateTrainerResponse(
                user.getUsername(),
                user.getFirstName(),
                user.getLastName(),
                trainer.getSpecialization().getTrainingTypeName(),
                user.getIsActive(),
                mapTrainees(trainer)
        );
    }

    public TrainerSummaryResponse toSummaryResponse(Trainer trainer) {
        User user = trainer.getUser();
        return new TrainerSummaryResponse(
                user.getUsername(),
                user.getFirstName(),
                user.getLastName(),
                trainer.getSpecialization().getTrainingTypeName()
        );
    }

    private List<TraineeSummaryResponse> mapTrainees(Trainer trainer) {
        return trainer.getTrainees().stream()
                .sorted(Comparator.comparing(t -> t.getUser().getUsername()))
                .map(this::toTraineeSummary)
                .toList();
    }

    private TraineeSummaryResponse toTraineeSummary(Trainee trainee) {
        return new TraineeSummaryResponse(
                trainee.getUser().getUsername(),
                trainee.getUser().getFirstName(),
                trainee.getUser().getLastName()
        );
    }
}
