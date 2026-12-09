--liquibase formatted sql

--changeset stroypartner:006-evm-package-view
CREATE VIEW stroypartner.evm_package_daily AS
WITH snapshots AS (
    SELECT w.project_id, pr.project_name, w.package_id, w.sequence_no,
           w.package_name, w.acceptance_criterion, p.report_date,
           w.planned_start, w.planned_end,
           CASE WHEN w.actual_start <= p.report_date THEN w.actual_start END AS actual_start_asof,
           CASE WHEN w.actual_end <= p.report_date THEN w.actual_end END AS actual_end_asof,
           w.budget, p.planned_fraction, p.completed_fraction,
           ROUND(w.budget * p.planned_fraction, 2) AS pv,
           ROUND(w.budget * p.completed_fraction, 2) AS ev,
           p.actual_cost AS ac
    FROM stroypartner.implementation_progress p
    JOIN stroypartner.implementation_work_packages w USING (package_id)
    JOIN stroypartner.implementation_projects pr USING (project_id)
)
SELECT snapshots.*,
       ev - ac AS cv,
       ev - pv AS sv,
       actual_end_asof - planned_end AS finish_delay_days
FROM snapshots;

COMMENT ON VIEW stroypartner.evm_package_daily IS
    'Накопительный снимок этапа на отчётную дату. Суммы в рублях, доли от 0 до 1.';
--rollback DROP VIEW stroypartner.evm_package_daily;

--changeset stroypartner:006-evm-project-view
CREATE VIEW stroypartner.evm_project_daily AS
WITH totals AS (
    SELECT project_id, report_date, SUM(pv) AS pv, SUM(ev) AS ev, SUM(ac) AS ac
    FROM stroypartner.evm_package_daily
    GROUP BY project_id, report_date
), budgets AS (
    SELECT project_id, SUM(budget) AS bac
    FROM stroypartner.implementation_work_packages
    GROUP BY project_id
), indicators AS (
    SELECT t.project_id, pr.project_name, t.report_date,
           pr.planned_start, pr.planned_end,
           CASE WHEN pr.actual_start <= t.report_date THEN pr.actual_start END AS actual_start_asof,
           CASE WHEN pr.actual_end <= t.report_date THEN pr.actual_end END AS actual_end_asof,
           b.bac, t.pv, t.ev, t.ac,
           t.ev - t.ac AS cv,
           t.ev - t.pv AS sv,
           t.ev / NULLIF(t.ac, 0) AS cpi,
           t.ev / NULLIF(t.pv, 0) AS spi,
           CASE WHEN t.ev > 0 AND t.ac > 0 THEN b.bac * t.ac / t.ev END AS eac
    FROM totals t
    JOIN budgets b USING (project_id)
    JOIN stroypartner.implementation_projects pr USING (project_id)
)
SELECT indicators.*,
       eac - ac AS etc,
       bac - eac AS vac,
       actual_end_asof - planned_end AS finish_delay_days
FROM indicators;

COMMENT ON VIEW stroypartner.evm_project_daily IS
    'Накопительный снимок проекта на отчётную дату. Для карточек выбирать одну дату.';
--rollback DROP VIEW stroypartner.evm_project_daily;
