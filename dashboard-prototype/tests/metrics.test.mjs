import test from 'node:test';
import assert from 'node:assert/strict';
import { transferMetrics, evmMetrics, salesMetrics, detectIssues, filterTransfers, slaMet, moneySum } from '../public/metrics.mjs';
import { lineChart, scatter, horizontalBars, esc } from '../public/charts.mjs';

const transfer = (extra = {}) => ({
  client_id: 1, transfer_id: 1, transfer_date: '2025-06-01T10:00:00+03:00',
  region: 'Московская область', client_type: 'Магазин', new_manager_id: 2,
  implementation_phase: 'TO_BE', process_version: 'TO_BE', abc_class: 'A', crm_abc_class: 'A',
  history_complete: true, terms_complete: true, orders_checked: true, next_action_set: true,
  first_contact_at: '2025-06-03T12:00:00+03:00', contact_deadline: '2025-06-03T18:00:00+03:00', contact_workdays: 2,
  task_count: 1, due_tasks: 1, overdue_tasks: 0, full_window: true, isolated_window: true,
  revenue_before: 100, revenue_after: 200, control_client_id: 7, control_revenue_before: 100, control_revenue_after: 150,
  profit_before: 20, profit_after: 30, ...extra,
});

test('repeat purchase excludes zero baseline, overlapping transfers and incomplete observation', () => {
  const rows = [transfer(), transfer({ transfer_id: 2, revenue_after: 0 }),
    transfer({ revenue_before: 0, revenue_after: 1000 }), transfer({ full_window: false }), transfer({ isolated_window: false })];
  const result = transferMetrics(rows);
  assert.equal(result.eligible, 2);
  assert.equal(result.repeat, .5);
  assert.equal(transferMetrics([]).repeat, null);
});

test('attempt completion and conversation are different; missing conversation is not zero days', () => {
  const result = transferMetrics([transfer(), transfer({ first_contact_at: null, contact_workdays: null, overdue_tasks: 0 })]);
  assert.equal(result.contactDays, 2);
  assert.equal(result.withoutContact, 1);
  assert.equal(result.sla, .5);
  assert.equal(result.overdue, 0);
  assert.equal(Boolean(slaMet(transfer({ first_contact_at: null }))), false);
});

test('indices use ratios of sums and monetary sums preserve cents', () => {
  const result = evmMetrics([{ budget: 100, pv: 100, ev: 50, actual_cost: 100 }, { budget: 900, pv: 900, ev: 900, actual_cost: 800 }]);
  assert.equal(result.bac, 1000);
  assert.equal(result.cpi, 950 / 900);
  assert.equal(result.spi, .95);
  assert.equal(result.cv, 50);
  assert.equal(evmMetrics([{ budget: 100, pv: 0, ev: 0, actual_cost: 0 }]).eac, null);
  assert.equal(moneySum([{ value: .1 }, { value: .2 }], 'value'), .3);
});

test('phase and applied process are separate filters', () => {
  const rows = [transfer({ implementation_phase: 'IMPLEMENTATION', process_version: 'AS_IS' }), transfer()];
  const found = filterTransfers({ transfers: rows }, { phase: 'IMPLEMENTATION', process: 'AS_IS' });
  assert.equal(found.length, 1);
  assert.equal(filterTransfers({ transfers: rows }, { from: '2025-06-02' }).length, 0);
});

test('issue detection uses observed records and does not mark incomplete windows as lost purchases', () => {
  assert.deepEqual(detectIssues([transfer()]), []);
  const rows = detectIssues([transfer({ full_window: false, revenue_after: 0, next_action_set: false, task_count: 0 })]);
  assert.ok(rows[0].reasons.includes('Нет задачи'));
  assert.ok(!rows[0].reasons.includes('Нет покупки за 60 дней'));
  assert.ok(detectIssues([transfer({ revenue_after: 70 })])[0].reasons.includes('Падение при соблюдённом SLA'));
});

test('shipment metrics count orders and shipments uniquely; gross profit can be negative', () => {
  const result = salesMetrics([{ client_id: 1, order_id: 1, shipment_id: 1, revenue: 10, cost: 15, quantity: 1 },
    { client_id: 1, order_id: 1, shipment_id: 1, revenue: 20, cost: 25, quantity: 2 }]);
  assert.equal(result.orders, 1); assert.equal(result.shipments, 1); assert.equal(result.profit, -10);
  assert.equal(result.margin, -1 / 3);
});

test('chart output handles empty selections and escapes labels', () => {
  assert.match(lineChart('empty', [], []), /Нет данных/);
  assert.match(scatter([]), /Нет данных/);
  assert.match(horizontalBars([]), /Нет данных/);
  assert.equal(esc('<img onerror="x">'), '&lt;img onerror=&quot;x&quot;&gt;');
  const svg = lineChart('x', ['2025-01-01'], [{ name: '<script>', values: [10] }]);
  assert.ok(!svg.includes('<script>')); assert.ok(!svg.includes('NaN'));
});
