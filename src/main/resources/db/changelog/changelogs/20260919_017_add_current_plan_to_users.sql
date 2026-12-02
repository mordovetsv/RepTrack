--liquibase formatted sql

--changeset mordovets:20260919_017_add_current_plan_to_users
ALTER TABLE users ADD COLUMN current_plan_id BIGINT
    CONSTRAINT fk_users_current_plan REFERENCES training_plans(id);

COMMENT ON COLUMN users.current_plan_id IS 'План, по которому пользователь тренируется сейчас; NULL, если план ещё не выбран';

CREATE INDEX idx_users_current_plan ON users (current_plan_id);

--rollback DROP INDEX idx_users_current_plan;
--rollback ALTER TABLE users DROP COLUMN current_plan_id;
