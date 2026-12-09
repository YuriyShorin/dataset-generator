import { readFile, mkdir, writeFile } from 'node:fs/promises';
import path from 'node:path';
import { queryPostgres, root } from '../db.mjs';

const directory = path.join(root, '..', 'build', 'fastbi-export');
await mkdir(directory, { recursive: true });
const cell = value => {
  let text = value == null ? '' : typeof value === 'object' ? JSON.stringify(value) : String(value);
  if (typeof value === 'string' && /^[=+@-]/.test(text)) text = "'" + text;
  return '"' + text.replaceAll('"', '""') + '"';
};
const names = ['transfers', 'sales', 'evm', 'clients', 'deals', 'funnel', 'tasks'];
const statements = [];
for (const name of names) {
  const source = (await readFile(path.join(root, 'sql/fast-bi', name + '.sql'), 'utf8')).trim().replace(/;$/, '');
  statements.push(`SELECT jsonb_build_object('name', '${name}', 'rows', coalesce(jsonb_agg(to_jsonb(q)), '[]'::jsonb)) FROM (${source}) q;`);
}
const batch = await queryPostgres(`BEGIN TRANSACTION ISOLATION LEVEL REPEATABLE READ READ ONLY; SET LOCAL TIME ZONE 'Europe/Moscow';
SELECT jsonb_build_object('meta', (SELECT jsonb_build_object('version', generator_version, 'seed', seed, 'cutoff', cutoff_date, 'exported_at', transaction_timestamp()) FROM stroypartner.generator_runs ORDER BY run_id DESC LIMIT 1));
${statements.join('\n')}
COMMIT;`);
const results = batch.split(/\r?\n/).filter(Boolean).map(line => JSON.parse(line));
if (!results[0]?.meta) throw new Error('Нет завершённого набора данных для экспорта');
await writeFile(path.join(directory, 'export-info.json'), JSON.stringify(results[0].meta, null, 2), 'utf8');
for (const { name, rows } of results.slice(1)) {
  if (!rows.length) { console.log(`${name}: источник пуст, CSV без заголовков не создаётся`); continue; }
  const keys = Object.keys(rows[0]);
  const text = '\ufeff' + [keys.map(cell).join(';'), ...rows.map(row => keys.map(key => cell(row[key])).join(';'))].join('\r\n') + '\r\n';
  await writeFile(path.join(directory, name + '.csv'), text, 'utf8');
  console.log(`${name}.csv: ${rows.length} строк`);
}
console.log(`UTF-8, разделитель ; — ${directory}`);
