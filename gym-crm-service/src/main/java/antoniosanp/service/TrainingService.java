package antoniosanp.service;

import antoniosanp.client.dto.TrainerWorkloadRequest;
import antoniosanp.client.dto.WorkloadActionType;
import antoniosanp.domain.Trainee;
import antoniosanp.domain.Trainer;
import antoniosanp.domain.Training;
import antoniosanp.dto.request.AddTrainingRequest;
import antoniosanp.dto.response.TraineeTrainingResponse;
import antoniosanp.dto.response.TrainerTrainingResponse;
import antoniosanp.event.WorkloadEvent;
import antoniosanp.exception.EntityNotFoundException;
import antoniosanp.exception.GlobalExceptionHandler;
import antoniosanp.exception.ValidationException;
import antoniosanp.mapper.TrainingMapper;
import antoniosanp.monitoring.metrics.GymMetrics;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import antoniosanp.repository.TraineeRepository;
import antoniosanp.repository.TrainerRepository;
import antoniosanp.repository.TrainingRepository;
import antoniosanp.repository.TrainingSpecifications;
import antoniosanp.validation.EntityValidator;

import java.time.LocalDate;
import java.util.List;

@Service
public class TrainingService {

    private static final Logger log = LoggerFactory.getLogger(TrainingService.class);

    private final TrainingRepository trainingRepository;
    private final TraineeRepository traineeRepository;
    private final TrainerRepository trainerRepository;
    private final TrainingMapper trainingMapper;
    private final EntityValidator entityValidator;
    private final GymMetrics gymMetrics;
    private final ApplicationEventPublisher eventPublisher;

    public TrainingService(
            TrainingRepository trainingRepository,
            TraineeRepository traineeRepository,
            TrainerRepository trainerRepository,
            TrainingMapper trainingMapper,
            EntityValidator entityValidator,
            GymMetrics gymMetrics,
            ApplicationEventPublisher eventPublisher
    ) {
        this.trainingRepository = trainingRepository;
        this.traineeRepository = traineeRepository;
        this.trainerRepository = trainerRepository;
        this.trainingMapper = trainingMapper;
        this.entityValidator = entityValidator;
        this.gymMetrics = gymMetrics;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public void addTraining(AddTrainingRequest request) {
        if (request == null) {
            throw new ValidationException("Add training request cannot be null");
        }

        Timer.Sample timerSample = gymMetrics.startTimer();

        Trainee trainee = traineeRepository.findByUsername(request.traineeUsername())
                .orElseThrow(() -> new EntityNotFoundException("Trainee not found: " + request.traineeUsername()));
        Trainer trainer = trainerRepository.findByUsername(request.trainerUsername())
                .orElseThrow(() -> new EntityNotFoundException("Trainer not found: " + request.trainerUsername()));

        Training training = trainingMapper.toEntity(request, trainee, trainer);
        entityValidator.validate(training);

        Training saved = trainingRepository.save(training);
        if (!trainee.getTrainers().contains(trainer)) {
            trainee.getTrainers().add(trainer);
            traineeRepository.save(trainee);
        }

        String specializationName = trainer.getSpecialization().getTrainingTypeName();
        gymMetrics.recordTrainingCreated(specializationName, saved.getTrainingDuration(), timerSample);

        TrainerWorkloadRequest workloadRequest = new TrainerWorkloadRequest(
                trainer.getUser().getUsername(),
                trainer.getUser().getFirstName(),
                trainer.getUser().getLastName(),
                trainer.getUser().getIsActive(),
                saved.getTrainingDate(),
                saved.getTrainingDuration(),
                WorkloadActionType.ADD
        );
        eventPublisher.publishEvent(new WorkloadEvent(workloadRequest, MDC.get(GlobalExceptionHandler.MDC_TRANSACTION_ID)));

        log.info("Added Training: id={}, name={}, trainee={}, trainer={}, type={}",
                saved.getId(), saved.getTrainingName(), request.traineeUsername(),
                request.trainerUsername(), specializationName);
    }

    @Transactional(readOnly = true)
    public List<TraineeTrainingResponse> getTraineeTrainings(
            String traineeUsername,
            LocalDate periodFrom,
            LocalDate periodTo,
            String trainerName,
            String trainingType
    ) {
        validateDateRange(periodFrom, periodTo);
        traineeRepository.findByUsername(traineeUsername)
                .orElseThrow(() -> new EntityNotFoundException("Trainee not found: " + traineeUsername));

        List<Training> trainings = trainingRepository.findAll(
                TrainingSpecifications.forTrainee(traineeUsername, periodFrom, periodTo, trainerName, trainingType),
                Sort.by(Sort.Direction.ASC, "trainingDate")
        );
        log.info("Fetched {} trainings for Trainee username={}", trainings.size(), traineeUsername);
        return trainings.stream()
                .map(trainingMapper::toTraineeTrainingResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TrainerTrainingResponse> getTrainerTrainings(
            String trainerUsername,
            LocalDate periodFrom,
            LocalDate periodTo,
            String traineeName
    ) {
        validateDateRange(periodFrom, periodTo);
        trainerRepository.findByUsername(trainerUsername)
                .orElseThrow(() -> new EntityNotFoundException("Trainer not found: " + trainerUsername));

        List<Training> trainings = trainingRepository.findAll(
                TrainingSpecifications.forTrainer(trainerUsername, periodFrom, periodTo, traineeName),
                Sort.by(Sort.Direction.ASC, "trainingDate")
        );
        log.info("Fetched {} trainings for Trainer username={}", trainings.size(), trainerUsername);
        return trainings.stream()
                .map(trainingMapper::toTrainerTrainingResponse)
                .toList();
    }

    private void validateDateRange(LocalDate periodFrom, LocalDate periodTo) {
        if (periodFrom != null && periodTo != null && periodFrom.isAfter(periodTo)) {
            throw new ValidationException("periodFrom (" + periodFrom + ") cannot be after periodTo (" + periodTo + ")");
        }
    }
}
