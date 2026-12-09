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
SELECT t.*, old.manager_name AS old_manager_name, new.manager_name AS new_manager_name,
       (history_complete AND terms_complete AND orders_checked AND next_action_set)::int AS complete_flag,
       coalesce(first_contact_at <= contact_deadline, false)::int AS sla_flag,
       (full_window AND isolated_window AND revenue_before > 0)::int AS repeat_denominator,
       (full_window AND isolated_window AND revenue_before > 0 AND revenue_after > 0)::int AS repeat_numerator,
       CASE WHEN full_window AND isolated_window AND control_client_id IS NOT NULL THEN revenue_before ELSE 0 END AS comparison_revenue_before,
       CASE WHEN full_window AND isolated_window AND control_client_id IS NOT NULL THEN revenue_after ELSE 0 END AS comparison_revenue_after,
       CASE WHEN full_window AND isolated_window AND control_client_id IS NOT NULL THEN control_revenue_before ELSE 0 END AS comparison_control_before,
       CASE WHEN full_window AND isolated_window AND control_client_id IS NOT NULL THEN control_revenue_after ELSE 0 END AS comparison_control_after,
       date_trunc('month', transfer_date)::date AS transfer_month
FROM transfer_rows t
JOIN stroypartner.managers old ON old.manager_id = t.old_manager_id
JOIN stroypartner.managers new ON new.manager_id = t.new_manager_id;
