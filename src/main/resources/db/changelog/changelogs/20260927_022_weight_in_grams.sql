--liquibase formatted sql

--changeset mordovets:20260927_022_weight_in_grams
-- Вес хранится целым числом граммов вместо NUMERIC(5,2) килограммов: целые
-- сравниваются и складываются без оглядки на scale, в отличие от BigDecimal,
-- где 60.00 и 60.0 не равны по equals.
ALTER TABLE goals ADD COLUMN weight_grams INT;
UPDATE goals SET weight_grams = ROUND(weight_kg * 1000);
ALTER TABLE goals ALTER COLUMN weight_grams SET NOT NULL;
ALTER TABLE goals DROP COLUMN weight_kg;

COMMENT ON COLUMN goals.weight_grams IS 'Целевой рабочий вес в граммах; 0 для упражнений с собственным весом';

ALTER TABLE sets ADD COLUMN weight_grams INT;
UPDATE sets SET weight_grams = ROUND(weight_kg * 1000);
ALTER TABLE sets ALTER COLUMN weight_grams SET NOT NULL;
ALTER TABLE sets DROP COLUMN weight_kg;

COMMENT ON COLUMN sets.weight_grams IS 'Фактический вес в граммах — копируется из цели в момент логирования';

ALTER TABLE body_weight_log ADD COLUMN weight_grams INT;
UPDATE body_weight_log SET weight_grams = ROUND(weight_kg * 1000);
ALTER TABLE body_weight_log ALTER COLUMN weight_grams SET NOT NULL;
ALTER TABLE body_weight_log DROP COLUMN weight_kg;

COMMENT ON COLUMN body_weight_log.weight_grams IS 'Вес тела в граммах';

--rollback ALTER TABLE goals ADD COLUMN weight_kg NUMERIC(5,2);
--rollback UPDATE goals SET weight_kg = weight_grams / 1000.0;
--rollback ALTER TABLE goals ALTER COLUMN weight_kg SET NOT NULL;
--rollback ALTER TABLE goals DROP COLUMN weight_grams;
--rollback ALTER TABLE sets ADD COLUMN weight_kg NUMERIC(5,2);
--rollback UPDATE sets SET weight_kg = weight_grams / 1000.0;
--rollback ALTER TABLE sets ALTER COLUMN weight_kg SET NOT NULL;
--rollback ALTER TABLE sets DROP COLUMN weight_grams;
--rollback ALTER TABLE body_weight_log ADD COLUMN weight_kg NUMERIC(5,2);
--rollback UPDATE body_weight_log SET weight_kg = weight_grams / 1000.0;
--rollback ALTER TABLE body_weight_log ALTER COLUMN weight_kg SET NOT NULL;
--rollback ALTER TABLE body_weight_log DROP COLUMN weight_grams;
