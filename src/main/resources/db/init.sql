-- Gym CRM PostgreSQL Schema & Initial Constant Data

CREATE TABLE IF NOT EXISTS users (
    id         BIGSERIAL    PRIMARY KEY,
    first_name VARCHAR(100) NOT NULL,
    last_name  VARCHAR(100) NOT NULL,
    username   VARCHAR(150) NOT NULL UNIQUE,
    password   VARCHAR(100) NOT NULL,
    is_active  BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS training_types (
    id                 BIGSERIAL    PRIMARY KEY,
    training_type_name VARCHAR(100) NOT NULL UNIQUE
);

CREATE TABLE IF NOT EXISTS trainees (
    id            BIGSERIAL    PRIMARY KEY,
    date_of_birth DATE,
    address       VARCHAR(255),
    user_id       BIGINT       NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS trainers (
    id                BIGSERIAL PRIMARY KEY,
    specialization_id BIGINT    NOT NULL REFERENCES training_types(id),
    user_id           BIGINT    NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS trainee_trainer (
    trainee_id BIGINT NOT NULL REFERENCES trainees(id) ON DELETE CASCADE,
    trainer_id BIGINT NOT NULL REFERENCES trainers(id) ON DELETE CASCADE,
    PRIMARY KEY (trainee_id, trainer_id)
);

CREATE TABLE IF NOT EXISTS trainings (
    id                BIGSERIAL    PRIMARY KEY,
    trainee_id        BIGINT       NOT NULL REFERENCES trainees(id) ON DELETE CASCADE,
    trainer_id        BIGINT       NOT NULL REFERENCES trainers(id),
    training_name     VARCHAR(150) NOT NULL,
    training_type_id  BIGINT       NOT NULL REFERENCES training_types(id),
    training_date     DATE         NOT NULL,
    training_duration INTEGER      NOT NULL CHECK (training_duration > 0)
);

-- Constant list of Training Types (read-only from the application)
INSERT INTO training_types (training_type_name) VALUES
    ('FITNESS'),
    ('YOGA'),
    ('ZUMBA'),
    ('STRETCHING'),
    ('RESISTANCE')
ON CONFLICT (training_type_name) DO NOTHING;
