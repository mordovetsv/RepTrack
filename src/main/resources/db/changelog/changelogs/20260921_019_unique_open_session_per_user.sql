--liquibase formatted sql

--changeset mordovets:20260921_019_unique_open_session_per_user
CREATE UNIQUE INDEX uq_workout_sessions_user_open
    ON workout_sessions (user_id)
    WHERE finished_at IS NULL;

COMMENT ON INDEX uq_workout_sessions_user_open IS 'У пользователя не может быть больше одной незавершённой тренировки одновременно';

--rollback DROP INDEX uq_workout_sessions_user_open;
