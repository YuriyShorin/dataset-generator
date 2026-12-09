import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import path from 'node:path';
import { queryPostgres, readDatabase, root } from '../db.mjs';

const data = await readDatabase(true);
const expected = { transfers: data.transfers.length, sales: data.sales.length, clients: data.clients.length,
  deals: data.deals.length, evm: data.evm.length, tasks: data.tasks.length,
  funnel: data.deals.reduce((n, d) => n + d.reached_stages.length, 0) };
for (const [name, count] of Object.entries(expected)) {
  const source = (await readFile(path.join(root, 'sql/fast-bi', name + '.sql'), 'utf8')).trim().replace(/;$/, '');
  assert.match(source, /^(SELECT|WITH)\b/);
  assert.ok(!/\b(CREATE|DROP|ALTER|TRUNCATE|INSERT|UPDATE|DELETE|BEGIN|COMMIT|SET)\b/i.test(source));
  const extra = name === 'sales' ? ", 'revenue', sum(revenue), 'profit', sum(gross_profit)" : '';
  const response = await queryPostgres(`BEGIN TRANSACTION READ ONLY; SET LOCAL TIME ZONE 'Europe/Moscow'; SELECT jsonb_build_object('count', count(*)${extra}) FROM (${source}) prepared_source; COMMIT;`);
  const result = JSON.parse(response);
  assert.equal(result.count, count, name);
  if (name === 'sales') { assert.equal(result.revenue, data.meta.revenue); assert.equal(result.profit, data.meta.profit); }
  console.log(`${name}: ${count} строк, OK`);
}
