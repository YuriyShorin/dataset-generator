--liquibase formatted sql
--changeset team3:005-generator-journal dbms:postgresql
CREATE SEQUENCE stroypartner.generator_runs_run_id_seq AS BIGINT;
CREATE TABLE stroypartner.generator_runs (
    run_id BIGINT DEFAULT nextval('stroypartner.generator_runs_run_id_seq'::regclass) PRIMARY KEY,
    seed INTEGER NOT NULL,
    configuration TEXT NOT NULL,
    generator_version VARCHAR(32) NOT NULL,
    period_start DATE NOT NULL,
    period_end DATE NOT NULL,
    cutoff_date DATE NOT NULL,
    record_counts TEXT NOT NULL,
    status VARCHAR(16) NOT NULL CHECK (status IN ('completed')),
    CHECK (period_start <= cutoff_date AND cutoff_date <= period_end)
);
ALTER SEQUENCE stroypartner.generator_runs_run_id_seq OWNED BY stroypartner.generator_runs.run_id;
CREATE SEQUENCE stroypartner.generator_anomalies_anomaly_id_seq AS BIGINT;
CREATE TABLE stroypartner.generator_anomalies (
    anomaly_id BIGINT DEFAULT nextval('stroypartner.generator_anomalies_anomaly_id_seq'::regclass) PRIMARY KEY,
    run_id BIGINT NOT NULL REFERENCES stroypartner.generator_runs (run_id),
    anomaly_type VARCHAR(32) NOT NULL CHECK (anomaly_type IN ('late_contact','incomplete','overload','missing_action','decline_with_sla','repeated_transfer','stale_crm','discount_margin','failed_attempt')),
    client_id BIGINT REFERENCES stroypartner.clients (client_id),
    transfer_id BIGINT REFERENCES stroypartner.client_transfers (transfer_id),
    manager_id BIGINT REFERENCES stroypartner.managers (manager_id),
    period_start DATE NOT NULL,
    period_end DATE NOT NULL,
    strength NUMERIC(8,3) NOT NULL CHECK (strength >= 0),
    parameters TEXT NOT NULL,
    observed_result TEXT NOT NULL,
    CHECK (period_end >= period_start),
    CHECK (client_id IS NOT NULL OR transfer_id IS NOT NULL OR manager_id IS NOT NULL)
);
ALTER SEQUENCE stroypartner.generator_anomalies_anomaly_id_seq OWNED BY stroypartner.generator_anomalies.anomaly_id;
CREATE INDEX ix_generator_anomalies_run ON stroypartner.generator_anomalies (run_id);
CREATE INDEX ix_generator_anomalies_client ON stroypartner.generator_anomalies (client_id);
CREATE INDEX ix_generator_anomalies_transfer ON stroypartner.generator_anomalies (transfer_id);
CREATE INDEX ix_generator_anomalies_manager ON stroypartner.generator_anomalies (manager_id);
COMMENT ON TABLE stroypartner.generator_runs IS 'Служебный журнал последнего атомарно сохранённого датасета; не признак BI. Ошибка запуска откатывает журнал вместе с данными.';
COMMENT ON TABLE stroypartner.generator_anomalies IS 'Назначенные сценарии отдельно от наблюдаемого результата; только для верификации, не для BI-признаков.';
--rollback DROP TABLE stroypartner.generator_anomalies;
--rollback DROP TABLE stroypartner.generator_runs;
