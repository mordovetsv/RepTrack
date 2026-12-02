--liquibase formatted sql

--changeset mordovets:20260919_016_goals_use_plan_exercise
DROP INDEX idx_goals_day_of_week;

ALTER TABLE goals ADD COLUMN plan_exercise_id BIGINT NOT NULL
    CONSTRAINT fk_goals_plan_exercise REFERENCES plan_exercises(id);

ALTER TABLE goals DROP COLUMN exercise_id;
ALTER TABLE goals DROP COLUMN day_of_week_id;

CREATE INDEX idx_goals_plan_exercise ON goals (plan_exercise_id);

--rollback DROP INDEX idx_goals_plan_exercise;
--rollback ALTER TABLE goals DROP COLUMN plan_exercise_id;
--rollback ALTER TABLE goals ADD COLUMN exercise_id BIGINT CONSTRAINT fk_goals_exercise REFERENCES exercises(id);
--rollback ALTER TABLE goals ADD COLUMN day_of_week_id SMALLINT;
--rollback CREATE INDEX idx_goals_day_of_week ON goals (day_of_week_id);
