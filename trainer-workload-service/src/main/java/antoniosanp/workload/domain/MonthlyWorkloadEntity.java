package antoniosanp.workload.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
        name = "monthly_workloads",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_trainer_year_month",
                columnNames = {"trainer_workload_id", "workload_year", "workload_month"}
        )
)
public class MonthlyWorkloadEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trainer_workload_id", nullable = false)
    private TrainerWorkloadEntity trainerWorkload;

    @Column(name = "workload_year", nullable = false)
    private int workloadYear;

    @Column(name = "workload_month", nullable = false)
    private int workloadMonth;

    @Column(name = "training_summary_duration", nullable = false)
    private int trainingSummaryDuration;

    public MonthlyWorkloadEntity() {
    }

    public MonthlyWorkloadEntity(int workloadYear, int workloadMonth, int trainingSummaryDuration) {
        this.workloadYear = workloadYear;
        this.workloadMonth = workloadMonth;
        this.trainingSummaryDuration = trainingSummaryDuration;
    }

    public Long getId() {
        return id;
    }

    public TrainerWorkloadEntity getTrainerWorkload() {
        return trainerWorkload;
    }

    public void setTrainerWorkload(TrainerWorkloadEntity trainerWorkload) {
        this.trainerWorkload = trainerWorkload;
    }

    public int getWorkloadYear() {
        return workloadYear;
    }

    public void setWorkloadYear(int workloadYear) {
        this.workloadYear = workloadYear;
    }

    public int getWorkloadMonth() {
        return workloadMonth;
    }

    public void setWorkloadMonth(int workloadMonth) {
        this.workloadMonth = workloadMonth;
    }

    public int getTrainingSummaryDuration() {
        return trainingSummaryDuration;
    }

    public void setTrainingSummaryDuration(int trainingSummaryDuration) {
        this.trainingSummaryDuration = trainingSummaryDuration;
    }
}
