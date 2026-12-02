--liquibase formatted sql

--changeset mordovets:20260919_014_create_training_plans
--preconditions onFail:MARK_RAN
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.tables WHERE table_name = 'training_plans'
CREATE TABLE training_plans (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    user_id BIGINT CONSTRAINT fk_training_plans_user REFERENCES users(id) ON DELETE CASCADE,
    is_custom BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

COMMENT ON TABLE training_plans IS 'Программа тренировок целиком (напр. Push Pull Legs) — глобальная либо кастомная';
COMMENT ON COLUMN training_plans.user_id IS 'NULL для дефолтных (глобальных) планов';

CREATE INDEX idx_training_plans_user ON training_plans (user_id);

-- та же проверка, что и для exercises: кастомный план обязан иметь владельца
ALTER TABLE training_plans ADD CONSTRAINT chk_custom_training_plan_has_user
CHECK (
    (is_custom = FALSE AND user_id IS NULL) OR
    (is_custom = TRUE  AND user_id IS NOT NULL)
);

--rollback DROP TABLE training_plans;
