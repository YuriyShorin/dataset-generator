import assert from 'node:assert/strict';
import { readDatabase } from '../db.mjs';
import { moneySum, transferMetrics, evmMetrics, group } from '../public/metrics.mjs';

const data = await readDatabase(true);
for (const [key, id] of Object.entries({ clients: 'client_id', managers: 'manager_id', products: 'product_id', transfers: 'transfer_id', tasks: 'task_id', deals: 'deal_id', sales: 'sale_line_id' })) {
  assert.equal(data[key].length, data.meta.counts[key], `${key}: cardinality`);
  assert.equal(new Set(data[key].map(r => r[id])).size, data[key].length, `${key}: unique IDs`);
}
assert.equal(moneySum(data.sales, 'revenue'), data.meta.revenue, 'Revenue must not be multiplied by joins');
assert.equal(moneySum(data.sales, s => s.revenue - s.cost), data.meta.profit, 'Gross profit reconciliation');
const clientIDs = new Set(data.clients.map(r => r.client_id));
const transfers = new Map(data.transfers.map(r => [r.transfer_id, r]));
for (const row of data.transfers) {
  assert.ok(clientIDs.has(row.client_id));
  assert.ok(row.contact_workdays == null || row.contact_workdays >= 0);
  const tasks = data.tasks.filter(t => t.transfer_id === row.transfer_id);
  assert.equal(tasks.length, row.task_count);
  const contacts = tasks.map(t => t.contact_at).filter(Boolean).sort((a, b) => Date.parse(a) - Date.parse(b));
  assert.equal(row.first_contact_at == null ? null : Date.parse(row.first_contact_at), contacts.length ? Date.parse(contacts[0]) : null);
}
for (const task of data.tasks) if (task.transfer_id) assert.equal(transfers.get(task.transfer_id).client_id, task.client_id);
for (const g of group(data.evm, 'report_date')) {
  assert.equal(g.rows.length, data.packages.length, 'Every report date must have all packages');
  const m = evmMetrics(g.rows);
  assert.equal(m.bac, moneySum(data.packages, 'budget'));
  assert.ok(m.pv >= 0 && m.pv <= m.bac && m.ev >= 0 && m.ev <= m.bac);
}
console.log(JSON.stringify({
  source: data.meta.source, version: data.meta.generator_version, seed: data.meta.seed,
  counts: data.meta.counts, revenue: data.meta.revenue, profit: data.meta.profit,
  process: group(data.transfers, 'process_version').map(g => ({ process: g.key, ...transferMetrics(g.rows) })),
  evm: evmMetrics(data.evm.filter(e => e.report_date === data.evm.at(-1)?.report_date)),
}, null, 2));
console.log('Проверка API-датасета: OK');
