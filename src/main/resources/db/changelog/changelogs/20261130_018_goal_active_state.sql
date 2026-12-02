--liquibase formatted sql

--changeset mordovets:20261130_018_goal_active_state
-- «Текущая» цель определяется флагом is_active: ровно одна активная на упражнение.
-- В запушенной схеме is_active уже был (DEFAULT TRUE) с не-уникальным индексом
-- idx_goals_user_active; здесь правим семантику: дефолт FALSE, активной помечаем
-- последнюю по created_at, индекс заменяем на частичный уникальный.
ALTER TABLE goals ALTER COLUMN is_active SET DEFAULT FALSE;

UPDATE goals SET is_active = FALSE;
UPDATE goals g
SET is_active = TRUE
WHERE g.id IN (
    SELECT DISTINCT ON (user_id, plan_exercise_id) id
    FROM goals
    ORDER BY user_id, plan_exercise_id, created_at DESC
);

COMMENT ON COLUMN goals.is_active IS 'Признак активной (текущей) цели; только одна активная цель на упражнение плана';

DROP INDEX idx_goals_user_active;

CREATE UNIQUE INDEX uq_goals_user_plan_exercise_active
    ON goals (user_id, plan_exercise_id)
    WHERE is_active;

COMMENT ON INDEX uq_goals_user_plan_exercise_active IS 'У пользователя не может быть больше одной активной цели по одному упражнению плана';

--rollback DROP INDEX uq_goals_user_plan_exercise_active;
--rollback CREATE INDEX idx_goals_user_active ON goals (user_id, is_active);
--rollback ALTER TABLE goals ALTER COLUMN is_active SET DEFAULT TRUE;
