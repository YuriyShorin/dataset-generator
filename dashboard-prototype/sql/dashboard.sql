-- Единственный источник показателей прототипа. Только чтение, без витрин и изменения схемы.
-- Одна согласованная транзакция; время событий и границы календарных дней — Europe/Moscow.
BEGIN TRANSACTION ISOLATION LEVEL REPEATABLE READ READ ONLY;
SET LOCAL TIME ZONE 'Europe/Moscow';
WITH run AS (
    SELECT * FROM stroypartner.generator_runs ORDER BY run_id DESC LIMIT 1
), client_rows AS (
    SELECT c.*, a.abc_class AS abc_class, a.revenue_12m, a.calculation_date AS abc_calculation_date,
           crm.abc_class AS crm_abc_class,
           (SELECT ca.manager_id FROM stroypartner.client_assignments ca
               WHERE ca.client_id = c.client_id AND ca.valid_from < (r.cutoff_date + 1)::timestamptz
               AND (ca.valid_to IS NULL OR ca.valid_to >= (r.cutoff_date + 1)::timestamptz)
               ORDER BY valid_from DESC LIMIT 1) AS current_manager_id
    FROM stroypartner.clients c
    CROSS JOIN run r
    LEFT JOIN LATERAL (
        SELECT abc_class, revenue_12m, calculation_date FROM stroypartner.client_abc_history a
        WHERE a.client_id = c.client_id AND a.calculation_date <= r.cutoff_date
        ORDER BY calculation_date DESC LIMIT 1
    ) a ON true
    LEFT JOIN LATERAL (
        SELECT abc_class FROM stroypartner.client_crm_abc_history h
        WHERE h.client_id = c.client_id AND h.recorded_at < (r.cutoff_date + 1)::timestamptz
        ORDER BY recorded_at DESC LIMIT 1
    ) crm ON true
), task_summary AS (
    SELECT transfer_id,
           min(contact_at) AS first_contact_at,
           min(due_at) FILTER (WHERE task_type = 'Первичный контакт') AS task_deadline,
           count(*)::int AS task_count,
           count(*) FILTER (WHERE task.status <> 'Отменена' AND due_at < (r.cutoff_date + 1)::timestamptz)::int AS due_tasks,
           count(*) FILTER (WHERE task.status <> 'Отменена' AND due_at < (r.cutoff_date + 1)::timestamptz
               AND (completed_at IS NULL OR completed_at > due_at))::int AS overdue_tasks
    FROM stroypartner.contact_tasks task CROSS JOIN run r
    WHERE transfer_id IS NOT NULL GROUP BY transfer_id
), transfer_rows AS (
    SELECT t.*, c.client_name, c.client_type, c.region,
           a.abc_class, crm.abc_class AS crm_abc_class,
           ts.first_contact_at,
           CASE WHEN ts.first_contact_at IS NOT NULL THEN (
               SELECT count(*)::int FROM stroypartner.calendar cal
               WHERE cal.date > t.transfer_date::date AND cal.date <= ts.first_contact_at::date AND cal.is_workday
           ) END AS contact_workdays,
           coalesce(ts.task_deadline, (
               SELECT (cal.date + TIME '18:00')::timestamptz
               FROM stroypartner.calendar cal WHERE cal.date > t.transfer_date::date AND cal.is_workday
               ORDER BY cal.date OFFSET 1 LIMIT 1
           )) AS contact_deadline,
           coalesce(ts.task_count, 0) AS task_count,
           coalesce(ts.due_tasks, 0) AS due_tasks,
           coalesce(ts.overdue_tasks, 0) AS overdue_tasks,
           (SELECT count(*)::int FROM stroypartner.client_assignments ca
               WHERE ca.manager_id = t.new_manager_id AND ca.valid_from <= t.transfer_date
               AND (ca.valid_to IS NULL OR ca.valid_to > t.transfer_date)) AS manager_load,
           s.revenue_before, s.revenue_after, s.profit_before, s.profit_after, s.first_purchase_after,
           (t.transfer_date::date - 60 >= greatest(r.period_start, c.start_date)
               AND t.transfer_date::date + 60 <= r.cutoff_date + 1) AS full_window,
           NOT EXISTS (SELECT 1 FROM stroypartner.client_transfers other
               WHERE other.client_id = t.client_id AND other.transfer_id <> t.transfer_id
               AND other.transfer_date::date BETWEEN t.transfer_date::date - 60 AND t.transfer_date::date + 60) AS isolated_window,
           control.client_id AS control_client_id, control.revenue_before AS control_revenue_before,
           control.revenue_after AS control_revenue_after
    FROM stroypartner.client_transfers t
    JOIN stroypartner.clients c USING (client_id)
    CROSS JOIN run r
    LEFT JOIN task_summary ts USING (transfer_id)
    LEFT JOIN LATERAL (
        SELECT abc_class FROM stroypartner.client_abc_history a
        WHERE a.client_id = t.client_id AND a.calculation_date < t.transfer_date::date
        ORDER BY calculation_date DESC LIMIT 1
    ) a ON true
    LEFT JOIN LATERAL (
        SELECT abc_class FROM stroypartner.client_crm_abc_history h
        WHERE h.client_id = t.client_id AND h.recorded_at <= t.transfer_date
        ORDER BY recorded_at DESC LIMIT 1
    ) crm ON true
    LEFT JOIN LATERAL (
        SELECT coalesce(sum(revenue) FILTER (WHERE shipment_date < t.transfer_date::date), 0) AS revenue_before,
               coalesce(sum(revenue) FILTER (WHERE shipment_date >= t.transfer_date::date), 0) AS revenue_after,
               coalesce(sum(revenue-cost) FILTER (WHERE shipment_date < t.transfer_date::date), 0) AS profit_before,
               coalesce(sum(revenue-cost) FILTER (WHERE shipment_date >= t.transfer_date::date), 0) AS profit_after,
               min(shipment_date) FILTER (WHERE shipment_date >= t.transfer_date::date AND revenue > 0) AS first_purchase_after
        FROM stroypartner.sales s
        WHERE s.client_id = t.client_id AND s.shipment_date >= t.transfer_date::date - 60
            AND s.shipment_date < t.transfer_date::date + 60
    ) s ON true
    LEFT JOIN LATERAL (
        SELECT c2.client_id,
               coalesce(sum(s2.revenue) FILTER (WHERE s2.shipment_date < t.transfer_date::date), 0) AS revenue_before,
               coalesce(sum(s2.revenue) FILTER (WHERE s2.shipment_date >= t.transfer_date::date), 0) AS revenue_after
        FROM stroypartner.clients c2
        LEFT JOIN stroypartner.sales s2 ON s2.client_id = c2.client_id
            AND s2.shipment_date >= t.transfer_date::date - 60 AND s2.shipment_date < t.transfer_date::date + 60
        WHERE c2.region = c.region AND c2.client_type = c.client_type AND c2.start_date <= t.transfer_date::date - 60
            AND NOT EXISTS (SELECT 1 FROM stroypartner.client_transfers ct WHERE ct.client_id = c2.client_id)
        GROUP BY c2.client_id
        ORDER BY abs(coalesce(sum(s2.revenue) FILTER (WHERE s2.shipment_date < t.transfer_date::date), 0) - s.revenue_before), c2.client_id
        LIMIT 1
    ) control ON true
), deal_stages AS (
    SELECT deal_id, array_agg(DISTINCT stage ORDER BY stage) AS reached_stages
    FROM stroypartner.deal_stage_history GROUP BY deal_id
), deal_rows AS (
    SELECT d.*, h.reached_stages FROM stroypartner.deals d LEFT JOIN deal_stages h USING (deal_id)
), evm_rows AS (
    SELECT p.*, w.project_id, w.package_name, w.sequence_no, w.budget,
           round(w.budget * p.planned_fraction, 2) AS pv,
           round(w.budget * p.completed_fraction, 2) AS ev
    FROM stroypartner.implementation_progress p
    JOIN stroypartner.implementation_work_packages w USING (package_id)
)
SELECT jsonb_build_object(
    'meta', (SELECT jsonb_build_object(
        'source', 'PostgreSQL / stroypartner', 'generated_at', statement_timestamp(),
        'generator_version', generator_version, 'seed', seed, 'period_start', period_start,
        'period_end', period_end, 'cutoff_date', cutoff_date, 'run_status', status,
        'revenue', (SELECT sum(revenue) FROM stroypartner.sales),
        'profit', (SELECT sum(revenue-cost) FROM stroypartner.sales),
        'counts', (SELECT jsonb_object_agg(name, total) FROM (
            SELECT 'clients' AS name, count(*) AS total FROM stroypartner.clients
            UNION ALL SELECT 'managers', count(*) FROM stroypartner.managers
            UNION ALL SELECT 'products', count(*) FROM stroypartner.products
            UNION ALL SELECT 'transfers', count(*) FROM stroypartner.client_transfers
            UNION ALL SELECT 'tasks', count(*) FROM stroypartner.contact_tasks
            UNION ALL SELECT 'deals', count(*) FROM stroypartner.deals
            UNION ALL SELECT 'sales', count(*) FROM stroypartner.sales
        ) counts)
    ) FROM run),
    'clients', (SELECT coalesce(jsonb_agg(to_jsonb(c) ORDER BY client_id), '[]'::jsonb) FROM client_rows c),
    'managers', (SELECT coalesce(jsonb_agg(to_jsonb(m) ORDER BY manager_id), '[]'::jsonb) FROM stroypartner.managers m),
    'products', (SELECT coalesce(jsonb_agg(to_jsonb(p) ORDER BY product_id), '[]'::jsonb) FROM stroypartner.products p),
    'transfers', (SELECT coalesce(jsonb_agg(to_jsonb(t) ORDER BY transfer_date, transfer_id), '[]'::jsonb) FROM transfer_rows t),
    'tasks', (SELECT coalesce(jsonb_agg(to_jsonb(t) ORDER BY task_id), '[]'::jsonb) FROM stroypartner.contact_tasks t),
    'deals', (SELECT coalesce(jsonb_agg(to_jsonb(d) ORDER BY deal_id), '[]'::jsonb) FROM deal_rows d),
    'sales', (SELECT coalesce(jsonb_agg(to_jsonb(s) ORDER BY sale_line_id), '[]'::jsonb) FROM stroypartner.sales s),
    'projects', (SELECT coalesce(jsonb_agg(to_jsonb(p) ORDER BY project_id), '[]'::jsonb) FROM stroypartner.implementation_projects p),
    'packages', (SELECT coalesce(jsonb_agg(to_jsonb(w) ORDER BY sequence_no), '[]'::jsonb) FROM stroypartner.implementation_work_packages w),
    'evm', (SELECT coalesce(jsonb_agg(to_jsonb(e) ORDER BY report_date, package_id), '[]'::jsonb) FROM evm_rows e)
);
COMMIT;
