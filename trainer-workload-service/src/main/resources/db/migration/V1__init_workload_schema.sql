CREATE TABLE IF NOT EXISTS trainer_workloads (
    id         BIGSERIAL    PRIMARY KEY,
    username   VARCHAR(100) NOT NULL UNIQUE,
    first_name VARCHAR(50)  NOT NULL,
    last_name  VARCHAR(50)  NOT NULL,
    is_active  BOOLEAN      NOT NULL
);

CREATE TABLE IF NOT EXISTS monthly_workloads (
    id                        BIGSERIAL PRIMARY KEY,
    trainer_workload_id       BIGINT    NOT NULL REFERENCES trainer_workloads(id) ON DELETE CASCADE,
    workload_year             INTEGER   NOT NULL,
    workload_month            INTEGER   NOT NULL,
    training_summary_duration INTEGER   NOT NULL,
    CONSTRAINT uk_trainer_year_month UNIQUE (trainer_workload_id, workload_year, workload_month)
);
