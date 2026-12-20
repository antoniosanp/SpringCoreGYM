package antoniosanp.mapper;

import antoniosanp.domain.Trainee;
import antoniosanp.domain.Trainer;
import antoniosanp.domain.Training;
import antoniosanp.domain.TrainingType;
import antoniosanp.domain.User;
import antoniosanp.dto.request.AddTrainingRequest;
import antoniosanp.dto.request.TraineeRegistrationRequest;
import antoniosanp.dto.request.TrainerRegistrationRequest;
import antoniosanp.dto.response.RegistrationResponse;
import antoniosanp.dto.response.TraineeProfileResponse;
import antoniosanp.dto.response.TraineeTrainingResponse;
import antoniosanp.dto.response.TrainerProfileResponse;
import antoniosanp.dto.response.TrainerTrainingResponse;
import antoniosanp.dto.response.TrainingTypeResponse;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class GymMappersTest {

    private final TraineeMapper traineeMapper = new TraineeMapper();
    private final TrainerMapper trainerMapper = new TrainerMapper();
    private final TrainingMapper trainingMapper = new TrainingMapper();
    private final TrainingTypeMapper trainingTypeMapper = new TrainingTypeMapper();

    @Test
    void traineeMapper_shouldMapRequestToEntityAndEntityToResponses() {
        Trainee entity = traineeMapper.toEntity(
                new TraineeRegistrationRequest(" John ", " Smith ", LocalDate.of(1998, 5, 15), "123 Main St")
        );
        assertEquals("John", entity.getUser().getFirstName());
        assertEquals("Smith", entity.getUser().getLastName());
        assertTrue(entity.getUser().getIsActive());

        entity.getUser().setUsername("John.Smith");
        entity.getUser().setPassword("$2a$10$hashedValueInDb");
        RegistrationResponse regRes = traineeMapper.toRegistrationResponse(entity, "Ab12Cd34Ef");
        assertEquals("John.Smith", regRes.username());
        assertEquals("Ab12Cd34Ef", regRes.password());

        Trainer trainer = new Trainer(2L, new TrainingType(1L, "FITNESS"),
                new User(2L, "Michael", "Brown", "Michael.Brown", "pass123456", true));
        entity.getTrainers().add(trainer);

        TraineeProfileResponse profile = traineeMapper.toProfileResponse(entity);
        assertEquals("John", profile.firstName());
        assertEquals(1, profile.trainers().size());
        assertEquals("FITNESS", profile.trainers().get(0).specialization());
    }

    @Test
    void trainerTrainingAndTypeMappers_shouldMapCorrectly() {
        TrainingType yoga = new TrainingType(2L, "YOGA");
        Trainer trainer = trainerMapper.toEntity(new TrainerRegistrationRequest("Sara", "Lee", "YOGA"), yoga);
        trainer.getUser().setUsername("Sara.Lee");
        trainer.getUser().setPassword("$2a$10$trainerHashedValue");
        RegistrationResponse trainerRegRes = trainerMapper.toRegistrationResponse(trainer, "Pass123456");
        assertEquals("Sara.Lee", trainerRegRes.username());
        assertEquals("Pass123456", trainerRegRes.password());

        Trainee trainee = new Trainee(1L, LocalDate.of(1998, 5, 15), "123 Main St",
                new User(1L, "John", "Smith", "John.Smith", "Pass123456", true));
        trainer.getTrainees().add(trainee);

        TrainerProfileResponse trainerProfile = trainerMapper.toProfileResponse(trainer);
        assertEquals("YOGA", trainerProfile.specialization());
        assertEquals(1, trainerProfile.trainees().size());

        Training training = trainingMapper.toEntity(
                new AddTrainingRequest("John.Smith", "Sara.Lee", " Morning Flow ", LocalDate.of(2026, 6, 1), 60),
                trainee, trainer
        );
        assertEquals("Morning Flow", training.getTrainingName());
        assertEquals(yoga, training.getTrainingType());

        TraineeTrainingResponse traineeTraining = trainingMapper.toTraineeTrainingResponse(training);
        assertEquals("Sara Lee", traineeTraining.trainerName());

        TrainerTrainingResponse trainerTraining = trainingMapper.toTrainerTrainingResponse(training);
        assertEquals("John Smith", trainerTraining.traineeName());

        TrainingTypeResponse typeResponse = trainingTypeMapper.toResponse(yoga);
        assertEquals(2L, typeResponse.trainingTypeId());
        assertEquals("YOGA", typeResponse.trainingType());
    }
}
