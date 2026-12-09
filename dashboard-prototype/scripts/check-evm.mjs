import assert from 'node:assert/strict';
import { queryPostgres } from '../db.mjs';
import { readFile, writeFile, mkdir } from 'node:fs/promises';
import { root } from '../db.mjs';
import path from 'node:path';

const result = JSON.parse(await queryPostgres(`
BEGIN TRANSACTION ISOLATION LEVEL REPEATABLE READ READ ONLY;
WITH history AS (
  SELECT p.*, w.actual_start, w.actual_end,
         lag(planned_fraction) OVER s AS previous_plan,
         lag(completed_fraction) OVER s AS previous_complete,
         lag(actual_cost) OVER s AS previous_cost
  FROM stroypartner.implementation_progress p
  JOIN stroypartner.implementation_work_packages w USING (package_id)
  WINDOW s AS (PARTITION BY package_id ORDER BY report_date)
), dates AS (SELECT DISTINCT report_date FROM history),
totals AS (
  SELECT p.report_date, sum(w.budget) AS bac,
         sum(round(w.budget*p.planned_fraction,2)) AS pv,
         sum(round(w.budget*p.completed_fraction,2)) AS ev, sum(p.actual_cost) AS ac
  FROM stroypartner.implementation_progress p
  JOIN stroypartner.implementation_work_packages w USING (package_id)
  GROUP BY p.report_date
)
SELECT jsonb_build_object(
 'version', (SELECT generator_version FROM stroypartner.generator_runs ORDER BY run_id DESC LIMIT 1),
 'content_digest', (SELECT md5(string_agg((to_jsonb(p)-'progress_id')::text, E'\\n' ORDER BY report_date,package_id)) FROM stroypartner.implementation_progress p),
 'chronology_violations', (SELECT count(*) FROM (SELECT report_date,lag(report_date) OVER (ORDER BY progress_id) AS previous_date FROM stroypartner.implementation_progress) p WHERE report_date<previous_date),
 'rows', (SELECT count(*) FROM history),
 'dates', (SELECT count(*) FROM dates),
 'packages', (SELECT count(*) FROM stroypartner.implementation_work_packages),
 'duplicates', (SELECT count(*) FROM (SELECT package_id,report_date FROM history GROUP BY 1,2 HAVING count(*)>1) d),
 'missing_snapshots', (SELECT count(*) FROM dates CROSS JOIN stroypartner.implementation_work_packages w
    WHERE NOT EXISTS (SELECT 1 FROM history h WHERE h.package_id=w.package_id AND h.report_date=dates.report_date)),
 'decreases', (SELECT count(*) FROM history WHERE planned_fraction<previous_plan OR completed_fraction<previous_complete OR actual_cost<previous_cost),
 'invalid_ranges', (SELECT count(*) FROM history WHERE planned_fraction NOT BETWEEN 0 AND 1 OR completed_fraction NOT BETWEEN 0 AND 1 OR actual_cost<0),
 'before_start_nonzero', (SELECT count(*) FROM history WHERE (actual_start IS NULL OR report_date<actual_start) AND (completed_fraction<>0 OR actual_cost<>0)),
 'after_finish_incomplete', (SELECT count(*) FROM history WHERE actual_end IS NOT NULL AND report_date>=actual_end AND completed_fraction<>1),
 'future_snapshots', (SELECT count(*) FROM history WHERE report_date>(SELECT max(cutoff_date) FROM stroypartner.generator_runs)),
 'id_order_example', (SELECT jsonb_agg(to_jsonb(p) ORDER BY progress_id) FROM (
    SELECT progress_id,package_id,report_date FROM history ORDER BY progress_id LIMIT 7) p),
 'milestones', (SELECT jsonb_agg(to_jsonb(t) ORDER BY report_date) FROM totals t
    WHERE report_date IN (SELECT planned_end FROM stroypartner.implementation_projects UNION SELECT actual_end FROM stroypartner.implementation_projects))
);
COMMIT;`));
for (const name of ['duplicates','missing_snapshots','decreases','invalid_ranges','before_start_nonzero','after_finish_incomplete','future_snapshots']) {
  assert.equal(result[name], 0, name);
}
const examples = result.id_order_example;
result.id_order_example = examples;
const baselinePath = path.join(root, '..', 'build', 'evm-baseline.json');
if (process.argv.includes('--baseline')) {
  await mkdir(path.dirname(baselinePath), { recursive: true });
  await writeFile(baselinePath, JSON.stringify({ content_digest: result.content_digest, rows: result.rows }, null, 2));
} else assert.equal(result.chronology_violations, 0, 'Снимки должны сохраняться последовательно по датам');
if (process.argv.includes('--compare-baseline')) {
  const baseline = JSON.parse(await readFile(baselinePath, 'utf8'));
  assert.equal(result.content_digest, baseline.content_digest, 'Значения снимков по этапу/дате должны сохраниться');
  assert.equal(result.rows, baseline.rows);
  result.values_unchanged = true;
}
console.log(JSON.stringify(result, null, 2));
console.log(process.argv.includes('--baseline') ? 'Сохранён контрольный отпечаток значений EVM до перегенерации.' : 'Проверка EVM: OK. Срезы записаны по датам, внутри даты — все пять этапов.');
