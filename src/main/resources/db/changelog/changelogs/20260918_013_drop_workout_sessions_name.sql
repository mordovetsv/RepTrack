--liquibase formatted sql

--changeset mordovets:20260918_013_drop_workout_sessions_name
ALTER TABLE workout_sessions DROP COLUMN name;

--rollback ALTER TABLE workout_sessions ADD COLUMN name VARCHAR(100);
--rollback COMMENT ON COLUMN workout_sessions.name IS 'Опциональное название: Грудь и трицепс';
