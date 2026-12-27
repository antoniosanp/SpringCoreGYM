package antoniosanp.workload.service;

import antoniosanp.workload.domain.MonthlyWorkloadEntity;
import antoniosanp.workload.domain.TrainerWorkloadEntity;
import antoniosanp.workload.dto.ActionType;
import antoniosanp.workload.dto.MonthSummaryResponse;
import antoniosanp.workload.dto.TrainerWorkloadSummaryResponse;
import antoniosanp.workload.dto.WorkloadUpdateRequest;
import antoniosanp.workload.dto.YearSummaryResponse;
import antoniosanp.workload.exception.ResourceNotFoundException;
import antoniosanp.workload.repository.TrainerWorkloadRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Service
public class WorkloadService {

    private static final Logger log = LoggerFactory.getLogger(WorkloadService.class);

    private final TrainerWorkloadRepository repository;

    public WorkloadService(TrainerWorkloadRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void updateWorkload(WorkloadUpdateRequest request) {
        int year = request.trainingDate().getYear();
        int month = request.trainingDate().getMonthValue();

        if (request.actionType() == ActionType.ADD) {
            handleAdd(request, year, month);
        } else {
            handleDelete(request, year, month);
        }
    }

    @Transactional(readOnly = true)
    public TrainerWorkloadSummaryResponse getSummary(String username, Integer year, Integer month) {
        TrainerWorkloadEntity trainer = repository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Trainer workload not found: " + username));

        Map<Integer, List<MonthlyWorkloadEntity>> groupedByYear = trainer.getMonthlyWorkloads().stream()
                .filter(entry -> year == null || entry.getWorkloadYear() == year)
                .filter(entry -> month == null || entry.getWorkloadMonth() == month)
                .collect(Collectors.groupingBy(
                        MonthlyWorkloadEntity::getWorkloadYear,
                        TreeMap::new,
                        Collectors.toList()
                ));

        List<YearSummaryResponse> years = groupedByYear.entrySet().stream()
                .map(entry -> new YearSummaryResponse(
                        entry.getKey(),
                        entry.getValue().stream()
                                .sorted(Comparator.comparingInt(MonthlyWorkloadEntity::getWorkloadMonth))
                                .map(m -> new MonthSummaryResponse(m.getWorkloadMonth(), m.getTrainingSummaryDuration()))
                                .toList()
                ))
                .toList();

        log.info("Retrieved workload summary: trainer={} yearFilter={} monthFilter={} yearsCount={}",
                username, year, month, years.size());

        return new TrainerWorkloadSummaryResponse(
                trainer.getUsername(),
                trainer.getFirstName(),
                trainer.getLastName(),
                trainer.getIsActive(),
                years
        );
    }

    private void handleAdd(WorkloadUpdateRequest request, int year, int month) {
        TrainerWorkloadEntity trainer = repository.findByUsername(request.trainerUsername())
                .orElseGet(() -> new TrainerWorkloadEntity(
                        request.trainerUsername(),
                        request.trainerFirstName(),
                        request.trainerLastName(),
                        request.isActive()
                ));

        trainer.setFirstName(request.trainerFirstName());
        trainer.setLastName(request.trainerLastName());
        trainer.setIsActive(request.isActive());

        Optional<MonthlyWorkloadEntity> existingMonth = findMonthEntry(trainer, year, month);
        if (existingMonth.isPresent()) {
            MonthlyWorkloadEntity entry = existingMonth.get();
            int previousDuration = entry.getTrainingSummaryDuration();
            int updatedDuration = previousDuration + request.trainingDuration();
            entry.setTrainingSummaryDuration(updatedDuration);
            log.info("Updated workload (ADD): trainer={} year={} month={} previousDuration={} newDuration={}",
                    request.trainerUsername(), year, month, previousDuration, updatedDuration);
        } else {
            trainer.addMonthlyWorkload(new MonthlyWorkloadEntity(year, month, request.trainingDuration()));
            log.info("Created monthly workload (ADD): trainer={} year={} month={} duration={}",
                    request.trainerUsername(), year, month, request.trainingDuration());
        }

        repository.save(trainer);
    }

    private void handleDelete(WorkloadUpdateRequest request, int year, int month) {
        Optional<TrainerWorkloadEntity> trainerOpt = repository.findByUsername(request.trainerUsername());
        if (trainerOpt.isEmpty()) {
            log.warn("Skipped workload DELETE: trainer not found username={}", request.trainerUsername());
            return;
        }

        TrainerWorkloadEntity trainer = trainerOpt.get();
        trainer.setFirstName(request.trainerFirstName());
        trainer.setLastName(request.trainerLastName());
        trainer.setIsActive(request.isActive());

        Optional<MonthlyWorkloadEntity> existingMonth = findMonthEntry(trainer, year, month);
        if (existingMonth.isEmpty()) {
            log.warn("Skipped workload DELETE: monthly entry not found trainer={} year={} month={}",
                    request.trainerUsername(), year, month);
            return;
        }

        MonthlyWorkloadEntity entry = existingMonth.get();
        int previousDuration = entry.getTrainingSummaryDuration();
        int updatedDuration = previousDuration - request.trainingDuration();

        if (updatedDuration <= 0) {
            trainer.removeMonthlyWorkload(entry);
            log.info("Removed monthly workload (DELETE): trainer={} year={} month={} previousDuration={} subtracted={}",
                    request.trainerUsername(), year, month, previousDuration, request.trainingDuration());
        } else {
            entry.setTrainingSummaryDuration(updatedDuration);
            log.info("Updated workload (DELETE): trainer={} year={} month={} previousDuration={} newDuration={}",
                    request.trainerUsername(), year, month, previousDuration, updatedDuration);
        }

        repository.save(trainer);
    }

    private Optional<MonthlyWorkloadEntity> findMonthEntry(TrainerWorkloadEntity trainer, int year, int month) {
        return trainer.getMonthlyWorkloads().stream()
                .filter(e -> e.getWorkloadYear() == year && e.getWorkloadMonth() == month)
                .findFirst();
    }
}
