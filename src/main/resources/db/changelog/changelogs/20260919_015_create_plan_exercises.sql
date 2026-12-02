--liquibase formatted sql

--changeset mordovets:20260919_015_create_plan_exercises
--preconditions onFail:MARK_RAN
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.tables WHERE table_name = 'plan_exercises'
CREATE TABLE plan_exercises (
    id BIGSERIAL PRIMARY KEY,
    training_plan_id BIGINT NOT NULL CONSTRAINT fk_plan_exercises_plan REFERENCES training_plans(id) ON DELETE CASCADE,
    exercise_id BIGINT NOT NULL CONSTRAINT fk_plan_exercises_exercise REFERENCES exercises(id),
    day_of_week_id SMALLINT NOT NULL CONSTRAINT fk_plan_exercises_day_of_week REFERENCES days_of_week(id),
    default_target_sets INT NOT NULL,
    default_target_reps INT NOT NULL
);

COMMENT ON TABLE plan_exercises IS 'Словарь: какое упражнение и в какой день недели входит в план. default_* — дефолтная схема подходов/повторений (вес персональный, см. goals)';
COMMENT ON COLUMN plan_exercises.default_target_sets IS 'Дефолтное количество подходов — источник первой цели пользователя по этому упражнению';
COMMENT ON COLUMN plan_exercises.default_target_reps IS 'Дефолтное количество повторений — источник первой цели пользователя по этому упражнению';

CREATE INDEX idx_plan_exercises_plan ON plan_exercises (training_plan_id);
CREATE INDEX idx_plan_exercises_exercise ON plan_exercises (exercise_id);

ALTER TABLE plan_exercises ADD CONSTRAINT uq_plan_exercises_plan_exercise_day
    UNIQUE (training_plan_id, exercise_id, day_of_week_id);

--rollback DROP TABLE plan_exercises;
