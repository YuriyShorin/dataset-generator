export const phaseNames = { AS_IS: 'До внедрения', IMPLEMENTATION: 'Внедрение', TO_BE: 'После внедрения' };
export const processNames = { AS_IS: 'Старый регламент', TO_BE: 'Новый регламент' };
export const phases = ['AS_IS', 'IMPLEMENTATION', 'TO_BE'];
export const stages = ['Заявка', 'Коммерческое предложение', 'Переговоры', 'Подтверждённый заказ'];
export const day = value => value ? String(value).slice(0, 10) : null;
export const ratio = (a, b) => b ? a / b : null;
export const sum = (rows, field) => rows.reduce((n, r) => n + Number(typeof field === 'function' ? field(r) : r[field] || 0), 0);
export const moneySum = (rows, field) => rows.reduce((n, r) => n + Math.round(Number(typeof field === 'function' ? field(r) : r[field] || 0) * 100), 0) / 100;
export const mean = values => values.length ? values.reduce((a, b) => a + b, 0) / values.length : null;
export const complete = t => t.history_complete === true && t.terms_complete === true && t.orders_checked === true && t.next_action_set === true;
export const comparable = t => t.full_window && t.isolated_window;
export const repeatEligible = t => comparable(t) && t.revenue_before > 0;
export const slaMet = t => t.first_contact_at && t.contact_deadline && Date.parse(t.first_contact_at) <= Date.parse(t.contact_deadline);
export const group = (rows, key) => {
  const map = new Map();
  for (const row of rows) {
    const value = typeof key === 'function' ? key(row) : row[key];
    if (!map.has(value)) map.set(value, []);
    map.get(value).push(row);
  }
  return [...map].map(([key, rows]) => ({ key, rows }));
};

export function transferMetrics(rows) {
  const eligible = rows.filter(repeatEligible);
  const matched = rows.filter(t => comparable(t) && t.control_client_id != null);
  const contacts = rows.filter(t => t.contact_workdays != null);
  const before = moneySum(matched, 'revenue_before');
  const after = moneySum(matched, 'revenue_after');
  return {
    count: rows.length,
    complete: ratio(rows.filter(complete).length, rows.length),
    contactDays: mean(contacts.map(t => t.contact_workdays)),
    withoutContact: rows.length - contacts.length,
    sla: ratio(rows.filter(slaMet).length, rows.length),
    overdue: ratio(sum(rows, 'overdue_tasks'), sum(rows, 'due_tasks')),
    eligible: eligible.length,
    repeat: ratio(eligible.filter(t => t.revenue_after > 0).length, eligible.length),
    matched: matched.length, before, after, revenueRatio: ratio(after, before),
    controlBefore: moneySum(matched, 'control_revenue_before'),
    controlAfter: moneySum(matched, 'control_revenue_after'),
    profitBefore: moneySum(matched, 'profit_before'), profitAfter: moneySum(matched, 'profit_after'),
  };
}

export function filterTransfers(data, filters) {
  return data.transfers.filter(t => {
    const date = day(t.transfer_date);
    return (!filters.from || date >= filters.from) && (!filters.to || date <= filters.to) &&
      (!filters.region || t.region === filters.region) && (!filters.type || t.client_type === filters.type) &&
      (!filters.manager || t.new_manager_id === Number(filters.manager)) &&
      (!filters.phase || t.implementation_phase === filters.phase) && (!filters.process || t.process_version === filters.process) &&
      (!filters.abc || t.abc_class === filters.abc);
  });
}

export function evmMetrics(rows) {
  const bac = moneySum(rows, 'budget');
  const pv = moneySum(rows, 'pv');
  const ev = moneySum(rows, 'ev');
  const ac = moneySum(rows, 'actual_cost');
  const cpi = ratio(ev, ac);
  const spi = ratio(ev, pv);
  const centsDifference = (a, b) => (Math.round(a * 100) - Math.round(b * 100)) / 100;
  const eac = ev > 0 && ac > 0 ? Math.round(bac * ac / ev * 100) / 100 : null;
  return { bac, pv, ev, ac, cpi, spi, cv: centsDifference(ev, ac), sv: centsDifference(ev, pv), eac, etc: eac == null ? null : centsDifference(eac, ac), vac: eac == null ? null : centsDifference(bac, eac) };
}

export function detectIssues(transfers) {
  // Только наблюдаемые факты; generator_anomalies не читается и не используется.
  return transfers.map(t => {
    const reasons = [];
    if (!t.first_contact_at) reasons.push('Нет разговора');
    else if (!slaMet(t)) reasons.push('Разговор позже SLA');
    if (!complete(t)) reasons.push('Неполная передача');
    if (!t.task_count) reasons.push('Нет задачи');
    if (repeatEligible(t) && !(t.revenue_after > 0)) reasons.push('Нет покупки за 60 дней');
    if (comparable(t) && t.revenue_before > 0 && t.revenue_after < t.revenue_before * 0.8) reasons.push('Выручка снизилась >20%');
    if (comparable(t) && t.revenue_before > 0 && t.revenue_after < t.revenue_before * 0.8 && slaMet(t)) reasons.push('Падение при соблюдённом SLA');
    if (t.abc_class && t.crm_abc_class && t.abc_class !== t.crm_abc_class) reasons.push('Расхождение ABC');
    return { ...t, reasons };
  }).filter(t => t.reasons.length);
}

export function salesMetrics(rows) {
  const revenue = moneySum(rows, 'revenue');
  const cost = moneySum(rows, 'cost');
  const profit = (Math.round(revenue * 100) - Math.round(cost * 100)) / 100;
  return { revenue, cost, profit, margin: ratio(profit, revenue),
    shipments: new Set(rows.map(s => s.shipment_id)).size, orders: new Set(rows.map(s => s.order_id)).size,
    clients: new Set(rows.map(s => s.client_id)).size, quantity: sum(rows, 'quantity') };
}
