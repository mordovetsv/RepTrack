--liquibase formatted sql

--changeset mordovets:20261130_023_create_recommendations
--preconditions onFail:MARK_RAN
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.tables WHERE table_name = 'recommendations'
-- Рекомендация — одна запись на генерацию. Доступность новой (не раньше 7 суток
-- и только после завершённой тренировки) — правило сервиса, а не БД-констрейнт:
-- окно скользящее и простым уникальным индексом не выражается.
CREATE TABLE recommendations (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL CONSTRAINT fk_recommendations_user REFERENCES users(id) ON DELETE CASCADE,
    text TEXT NOT NULL,
    generated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

COMMENT ON TABLE recommendations IS 'Сгенерированные ИИ рекомендации по тренировкам';
COMMENT ON COLUMN recommendations.text IS 'Текст рекомендации; заголовок и дисклеймер рендерит сервис';
COMMENT ON COLUMN recommendations.generated_at IS 'Момент получения рекомендации; от него отсчитываются 7 суток до следующей';

CREATE INDEX idx_recommendations_user_generated
    ON recommendations (user_id, generated_at DESC);

--rollback DROP TABLE recommendations;
