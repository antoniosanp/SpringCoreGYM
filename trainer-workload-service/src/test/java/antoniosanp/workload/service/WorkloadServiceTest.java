package antoniosanp.workload.service;

import antoniosanp.workload.domain.MonthlyWorkloadEntity;
import antoniosanp.workload.domain.TrainerWorkloadEntity;
import antoniosanp.workload.dto.ActionType;
import antoniosanp.workload.dto.TrainerWorkloadSummaryResponse;
import antoniosanp.workload.dto.WorkloadUpdateRequest;
import antoniosanp.workload.exception.ResourceNotFoundException;
import antoniosanp.workload.repository.TrainerWorkloadRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkloadServiceTest {

    @Mock
    private TrainerWorkloadRepository repository;

    private WorkloadService workloadService;

    @BeforeEach
    void setUp() {
        workloadService = new WorkloadService(repository);
    }

    @Test
    void updateWorkload_addNewTrainerAndMonth_savesEntity() {
        WorkloadUpdateRequest request = new WorkloadUpdateRequest(
                "John.Doe", "John", "Doe", true,
                LocalDate.of(2026, 3, 15), 60, ActionType.ADD
        );
        when(repository.findByUsername("John.Doe")).thenReturn(Optional.empty());

        workloadService.updateWorkload(request);

        ArgumentCaptor<TrainerWorkloadEntity> captor = ArgumentCaptor.forClass(TrainerWorkloadEntity.class);
        verify(repository).save(captor.capture());

        TrainerWorkloadEntity saved = captor.getValue();
        assertEquals("John.Doe", saved.getUsername());
        assertEquals("John", saved.getFirstName());
        assertEquals("Doe", saved.getLastName());
        assertTrue(saved.getIsActive());
        assertEquals(1, saved.getMonthlyWorkloads().size());
        assertEquals(2026, saved.getMonthlyWorkloads().get(0).getWorkloadYear());
        assertEquals(3, saved.getMonthlyWorkloads().get(0).getWorkloadMonth());
        assertEquals(60, saved.getMonthlyWorkloads().get(0).getTrainingSummaryDuration());
    }

    @Test
    void updateWorkload_addExistingMonth_accumulatesDurationAndUpdatesProfile() {
        TrainerWorkloadEntity existing = new TrainerWorkloadEntity("John.Doe", "John", "Old", false);
        existing.addMonthlyWorkload(new MonthlyWorkloadEntity(2026, 3, 45));
        when(repository.findByUsername("John.Doe")).thenReturn(Optional.of(existing));

        WorkloadUpdateRequest request = new WorkloadUpdateRequest(
                "John.Doe", "Johnny", "Doe", true,
                LocalDate.of(2026, 3, 20), 30, ActionType.ADD
        );

        workloadService.updateWorkload(request);

        verify(repository).save(existing);
        assertEquals("Johnny", existing.getFirstName());
        assertEquals("Doe", existing.getLastName());
        assertTrue(existing.getIsActive());
        assertEquals(1, existing.getMonthlyWorkloads().size());
        assertEquals(75, existing.getMonthlyWorkloads().get(0).getTrainingSummaryDuration());
    }

    @Test
    void updateWorkload_deletePartialDuration_subtractsDuration() {
        TrainerWorkloadEntity existing = new TrainerWorkloadEntity("John.Doe", "John", "Doe", true);
        existing.addMonthlyWorkload(new MonthlyWorkloadEntity(2026, 3, 90));
        when(repository.findByUsername("John.Doe")).thenReturn(Optional.of(existing));

        WorkloadUpdateRequest request = new WorkloadUpdateRequest(
                "John.Doe", "John", "Doe", true,
                LocalDate.of(2026, 3, 10), 40, ActionType.DELETE
        );

        workloadService.updateWorkload(request);

        verify(repository).save(existing);
        assertEquals(1, existing.getMonthlyWorkloads().size());
        assertEquals(50, existing.getMonthlyWorkloads().get(0).getTrainingSummaryDuration());
    }

    @Test
    void updateWorkload_deleteFullOrExcessDuration_removesMonthEntry() {
        TrainerWorkloadEntity existing = new TrainerWorkloadEntity("John.Doe", "John", "Doe", true);
        existing.addMonthlyWorkload(new MonthlyWorkloadEntity(2026, 3, 40));
        when(repository.findByUsername("John.Doe")).thenReturn(Optional.of(existing));

        WorkloadUpdateRequest request = new WorkloadUpdateRequest(
                "John.Doe", "John", "Doe", true,
                LocalDate.of(2026, 3, 10), 60, ActionType.DELETE
        );

        workloadService.updateWorkload(request);

        verify(repository).save(existing);
        assertTrue(existing.getMonthlyWorkloads().isEmpty());
    }

    @Test
    void updateWorkload_deleteMissingTrainer_skipsSave() {
        when(repository.findByUsername("Unknown.Trainer")).thenReturn(Optional.empty());

        WorkloadUpdateRequest request = new WorkloadUpdateRequest(
                "Unknown.Trainer", "Unknown", "Trainer", true,
                LocalDate.of(2026, 3, 10), 30, ActionType.DELETE
        );

        workloadService.updateWorkload(request);

        verify(repository, never()).save(any());
    }

    @Test
    void updateWorkload_deleteMissingMonth_skipsSave() {
        TrainerWorkloadEntity existing = new TrainerWorkloadEntity("John.Doe", "John", "Doe", true);
        existing.addMonthlyWorkload(new MonthlyWorkloadEntity(2026, 2, 40));
        when(repository.findByUsername("John.Doe")).thenReturn(Optional.of(existing));

        WorkloadUpdateRequest request = new WorkloadUpdateRequest(
                "John.Doe", "John", "Doe", true,
                LocalDate.of(2026, 3, 10), 30, ActionType.DELETE
        );

        workloadService.updateWorkload(request);

        verify(repository, never()).save(any());
    }

    @Test
    void getSummary_withAndWithoutFilters_returnsSortedHierarchy() {
        TrainerWorkloadEntity existing = new TrainerWorkloadEntity("John.Doe", "John", "Doe", true);
        existing.addMonthlyWorkload(new MonthlyWorkloadEntity(2026, 5, 120));
        existing.addMonthlyWorkload(new MonthlyWorkloadEntity(2025, 11, 60));
        existing.addMonthlyWorkload(new MonthlyWorkloadEntity(2026, 2, 90));
        when(repository.findByUsername("John.Doe")).thenReturn(Optional.of(existing));

        TrainerWorkloadSummaryResponse full = workloadService.getSummary("John.Doe", null, null);
        assertEquals("John.Doe", full.trainerUsername());
        assertEquals(2, full.years().size());
        assertEquals(2025, full.years().get(0).year());
        assertEquals(2026, full.years().get(1).year());
        assertEquals(2, full.years().get(1).months().get(0).month());
        assertEquals(5, full.years().get(1).months().get(1).month());

        TrainerWorkloadSummaryResponse filtered = workloadService.getSummary("John.Doe", 2026, 2);
        assertEquals(1, filtered.years().size());
        assertEquals(1, filtered.years().get(0).months().size());
        assertEquals(90, filtered.years().get(0).months().get(0).trainingSummaryDuration());
    }

    @Test
    void getSummary_missingTrainer_throwsNotFound() {
        when(repository.findByUsername("Missing.Trainer")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> workloadService.getSummary("Missing.Trainer", null, null));
    }
}
