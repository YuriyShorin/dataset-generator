import { phaseNames, processNames, phases, stages, day, ratio, sum, moneySum, mean, complete, comparable, repeatEligible, slaMet, group, transferMetrics, filterTransfers, evmMetrics, detectIssues, salesMetrics } from './metrics.mjs';
import { esc, colors, compact, number, pct, date, month, lineChart, horizontalBars, scatter, boxplot, donut } from './charts.mjs';
import { views, activeView, composeScreen } from './layout.mjs';

const $ = id => document.getElementById(id);
const pages = {
  overview: ['Обзор', 'Передача клиентов под контролем', 'Результаты передачи, качество первого контакта и повторные покупки.', 'M3 3h7v7H3z M14 3h7v7h-7z M3 14h7v7H3z M14 14h7v7h-7z'],
  transfers: ['Передачи клиентов', 'От передачи — к следующей покупке', 'История ответственности, полнота и соблюдение срока разговора.', 'M4 7h16m-4-4 4 4-4 4M20 17H4m4-4-4 4 4 4'],
  sales: ['Продажи и прибыль', 'Коммерческий результат', 'Состоявшиеся отгрузки, скидки и валовая прибыль без НДС.', 'M4 20V10m8 10V4m8 16v-7'],
  deals: ['Воронка сделок', 'Как возможности становятся заказами', 'Уникальные сделки по пройденным этапам и результаты закрытия.', 'M3 4h18l-6 8v7l-6 2v-9z'],
  clients: ['Клиенты и ABC', 'Клиентский портфель', 'Расчётный ABC и записанный CRM-класс на дату среза.', 'M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8M22 21v-2a4 4 0 0 0-3-3.8M16 3.2a4 4 0 0 1 0 7.6'],
  issues: ['Наблюдения и задачи', 'Где требуется внимание', 'Отклонения из фактических событий и существующие задачи на контакт.', 'M12 3 2 21h20L12 3zM12 9v5m0 3v1'],
  evm: ['Внедрение и EVM', 'План, выполненный объём и затраты', 'Пять этапов внедрения. Исходный бюджет и фактический прогресс.', 'M3 20h18M6 16V8m6 8V4m6 12v-5'],
  method: ['Процесс и методика', 'От данных — к решению', 'Границы прототипа, формулы, процессы и перенос в Fast BI.', 'M4 3h13l3 3v15H4zM8 8h8M8 12h8M8 16h5'],
};
const state = { data: null, page: 'overview', views: {}, filters: {}, hidden: new Set(), queries: {}, tablePages: {}, reason: '', taskStatus: '', evmDate: '', error: null };
let clients = new Map(), managers = new Map(), products = new Map(), deals = new Map(), tables = new Map();
const labelManager = id => managers.get(id)?.manager_name || 'Не задан';
const labelClient = id => clients.get(id)?.client_name || 'Не задан';
const clientLink = (id, text) => `<button class="link-button" data-client="${id}">${esc(text || labelClient(id))}</button>`;
const badge = (text, color = '') => `<span class="badge ${color}">${esc(text)}</span>`;
const currency = value => value == null ? '—' : `${compact(value)} ₽`;
const exactMoney = value => value == null ? '—' : `${number(value, 2)} ₽`;
const foot = text => `<p class="footnote">${text}</p>`;
const panel = (title, sub, body, tag = '') => `<section class="panel"><div class="panel-head"><div><h2>${esc(title)}</h2><div class="subtitle">${esc(sub)}</div></div>${tag ? `<span class="tag">${esc(tag)}</span>` : ''}</div>${body}</section>`;
const kpi = (title, value, note, options = {}) => `<article class="kpi"><div class="kpi-label">${esc(title)}${options.tip ? `<span class="info" title="${esc(options.tip)}">ⓘ</span>` : ''}</div><div class="kpi-value ${options.class || ''}">${esc(value)}${options.unit ? `<span class="kpi-unit">${esc(options.unit)}</span>` : ''}</div><div class="kpi-note">${esc(note)}</div>${options.progress != null ? `<div class="kpi-bar"><i style="width:${Math.max(0, Math.min(100, options.progress * 100))}%"></i></div>` : ''}</article>`;
const chartOptions = extra => ({ hidden: state.hidden, ...extra });
const percentLine = extra => chartOptions({ min: 0, max: 1, format: pct, ...extra });
const insight = html => `<div class="insight"><span class="insight-icon">↗</span><div>${html}</div></div>`;
const sortedGroup = (rows, key) => group(rows, key).sort((a, b) => String(a.key).localeCompare(String(b.key), 'ru'));

function table(id, columns, inputRows, options = {}) {
  const query = (state.queries[id] || '').toLocaleLowerCase('ru');
  const rows = query ? inputRows.filter(r => JSON.stringify(r).toLocaleLowerCase('ru').includes(query)) : inputRows;
  const size = options.size || Math.max(4, Math.min(10, Math.floor((window.innerHeight - (id === 'issues' ? 470 : 360)) / 46)));
  const maxPage = Math.max(0, Math.ceil(rows.length / size) - 1);
  const current = Math.min(maxPage, state.tablePages[id] || 0);
  state.tablePages[id] = current;
  tables.set(id, { rows, columns });
  return `<div class="table-toolbar"><input class="table-search" type="search" data-search="${id}" value="${esc(state.queries[id] || '')}" placeholder="Поиск по строкам…" aria-label="Поиск в таблице"><span class="muted" style="font-size:10px">${number(rows.length)} записей</span><button class="button small" style="margin-left:auto" data-export="${id}">↓ CSV</button></div><div class="table-wrap"><table><thead><tr>${columns.map(c => `<th>${esc(c.label)}</th>`).join('')}</tr></thead><tbody>${rows.length ? rows.slice(current * size, (current + 1) * size).map(r => `<tr>${columns.map(c => `<td class="${c.class || ''}">${c.render ? c.render(r) : esc(r[c.key] ?? '—')}</td>`).join('')}</tr>`).join('') : `<tr><td colspan="${columns.length}"><div class="empty" style="min-height:80px">Нет подходящих строк</div></td></tr>`}</tbody></table></div><div class="pager"><span>${rows.length ? `${current * size + 1}–${Math.min(rows.length, (current + 1) * size)} из ${number(rows.length)}` : '0 записей'}</span><div><button class="button small" data-page-table="${id}" data-step="-1" ${current === 0 ? 'disabled' : ''}>←</button><span>${current + 1} / ${maxPage + 1}</span><button class="button small" data-page-table="${id}" data-step="1" ${current >= maxPage ? 'disabled' : ''}>→</button></div></div>`;
}

function selectField(key, title, values) {
  return `<div class="field"><label for="filter-${key}">${esc(title)}</label><select id="filter-${key}" data-filter="${key}"><option value="">Все</option>${values.map(v => { const [value, label] = Array.isArray(v) ? v : [v, v]; return `<option value="${esc(value)}" ${String(state.filters[key] || '') === String(value) ? 'selected' : ''}>${esc(label)}</option>`; }).join('')}</select></div>`;
}

function renderFilters() {
  const d = state.data, f = state.filters;
  const transferScope = ['overview', 'transfers', 'issues'].includes(state.page);
  const hidden = ['evm', 'method'].includes(state.page);
  $('filters').classList.toggle('hidden', hidden);
  if (hidden) return;
  const opened = document.querySelector('#filter-details')?.open;
  const active = ['region', 'type', ...(state.page !== 'clients' ? ['manager'] : []), ...(transferScope ? ['phase', 'process', 'abc'] : [])].filter(key => f[key]).length;
  const summary = `${date(f.from)} — ${date(f.to)}${f.region ? ' · ' + f.region : ''}${f.type ? ' · ' + f.type : ''}`;
  $('filters').innerHTML = `<details id="filter-details" ${opened ? 'open' : ''}><summary><span class="filter-summary">${esc(summary)}</span><span class="filter-toggle">Фильтры${active ? ' · ' + active : ''} <span aria-hidden="true">⌄</span></span></summary><div class="filter-controls"><div class="field"><label for="filter-from">Начало периода</label><input id="filter-from" type="date" data-filter="from" min="${d.meta.period_start}" max="${d.meta.cutoff_date}" value="${f.from}"></div><div class="field"><label for="filter-to">Конец периода</label><input id="filter-to" type="date" data-filter="to" min="${d.meta.period_start}" max="${d.meta.cutoff_date}" value="${f.to}"></div>` +
    selectField('region', 'Регион клиента', [...new Set(d.clients.map(c => c.region))].sort()) +
    selectField('type', 'Тип клиента', [...new Set(d.clients.map(c => c.client_type))].sort()) +
    (state.page !== 'clients' ? selectField('manager', transferScope ? 'Принимающий менеджер' : 'Ответственный за сделку', d.managers.map(m => [m.manager_id, m.manager_name])) : '') +
    (transferScope ? selectField('phase', 'Календарная стадия', phases.map(p => [p, phaseNames[p]])) + selectField('process', 'Применённый регламент', Object.entries(processNames)) + selectField('abc', 'Расчётный ABC до передачи', ['A', 'B', 'C', 'N']) : '') +
    `<div class="filter-foot"><span>${state.page === 'clients' ? 'Период ограничивает продажи; ABC показан на срез генератора. Список включает клиентов без покупок.' : transferScope ? 'Период — дата передачи. ABC — последний расчёт строго до неё. Отсутствие результата не заменяется нулём.' : state.page === 'sales' ? 'Период — дата отгрузки. Менеджер — ответственный за сделку; текущий владелец клиента не подменяет историю.' : 'Период — дата создания сделки. Открытые сделки не входят в знаменатель конверсии закрытых.'}</span><button class="reset" id="reset-filters">Сбросить фильтры</button><button class="button small" id="close-filters">Готово</button></div></div></details>`;
}

function visibleSales(ignoreDate = false) {
  const f = state.filters;
  return state.data.sales.filter(s => {
    const c = clients.get(s.client_id), d = deals.get(s.deal_id);
    return (ignoreDate || ((!f.from || s.shipment_date >= f.from) && (!f.to || s.shipment_date <= f.to))) &&
      (!f.region || c.region === f.region) && (!f.type || c.client_type === f.type) && (!f.manager || state.page === 'clients' || d.manager_id === Number(f.manager));
  });
}

function visibleDeals() {
  const f = state.filters;
  return state.data.deals.filter(d => {
    const c = clients.get(d.client_id), created = day(d.created_at);
    return created >= f.from && created <= f.to && (!f.region || c.region === f.region) &&
      (!f.type || c.client_type === f.type) && (!f.manager || d.manager_id === Number(f.manager));
  });
}

function transferColumns() {
  return [
    { label: 'Клиент / передача', render: t => `${clientLink(t.client_id)}<span class="cell-note">№ ${t.transfer_id} · ${esc(t.region)}</span>` },
    { label: 'Дата', render: t => date(t.transfer_date) },
    { label: 'Новый менеджер', render: t => esc(labelManager(t.new_manager_id)) },
    { label: 'Стадия / регламент', render: t => `${badge(phaseNames[t.implementation_phase], t.implementation_phase === 'TO_BE' ? 'green' : t.implementation_phase === 'IMPLEMENTATION' ? 'orange' : '')}<span class="cell-note">${esc(processNames[t.process_version])}</span>` },
    { label: 'Полнота', render: t => badge(complete(t) ? 'Полная' : 'Неполная', complete(t) ? 'green' : 'orange') },
    { label: 'Разговор', render: t => t.first_contact_at ? `${number(t.contact_workdays)} раб. дн.<span class="cell-note">${date(t.first_contact_at)}</span>` : badge('Нет разговора', 'red') },
    { label: 'Покупка 60 дней', render: t => !repeatEligible(t) ? '<span class="muted" title="Нет полной базы/окна или рядом другая передача">Не сравниваем</span>' : badge(t.revenue_after > 0 ? 'Есть' : 'Нет', t.revenue_after > 0 ? 'green' : 'red') },
  ];
}

function overview() {
  const rows = filterTransfers(state.data, state.filters), m = transferMetrics(rows);
  const byPhase = phases.map(key => ({ key, rows: rows.filter(t => t.implementation_phase === key) })).map(g => ({ ...g, m: transferMetrics(g.rows) }));
  const first = byPhase[0].m, last = byPhase[2].m;
  const delta = first.repeat != null && last.repeat != null ? number((last.repeat - first.repeat) * 100, 1) : null;
  const monthly = sortedGroup(rows, t => day(t.transfer_date).slice(0, 7));
  const labels = monthly.map(g => g.key + '-01');
  const matched = rows.filter(t => comparable(t) && t.control_client_id);
  const cmp = transferMetrics(matched);
  const controlRatio = ratio(cmp.controlAfter, cmp.controlBefore);
  const heatMonths = [...new Set(rows.map(t => day(t.transfer_date).slice(0, 7)))].sort();
  const heatRegions = [...new Set(rows.map(t => t.region))].sort();
  const heat = heatMonths.length ? `<div class="heatmap"><table><thead><tr><th>Полнота передачи</th>${heatMonths.map(m => `<th>${esc(month(m))}</th>`).join('')}</tr></thead><tbody>${heatRegions.map(region => `<tr><th>${esc(region.replace(' область', ' обл.'))}</th>${heatMonths.map(m => {
    const rr = rows.filter(t => t.region === region && day(t.transfer_date).startsWith(m));
    const value = ratio(rr.filter(complete).length, rr.length);
    return `<td style="background:${value == null ? '#f1f4f1' : `rgba(81,157,101,${.08 + value * .57})`};color:${value > .7 ? '#24512e' : '#69846d'}" title="${esc(region)} · ${m}; n=${rr.length}">${value == null ? '—' : number(value * 100) + '%'}</td>`;
  }).join('')}</tr>`).join('')}</tbody></table></div>` : '<div class="empty">Нет передач в выбранном периоде</div>';
  return `<div class="timeline"><div><strong>До внедрения</strong>До ${date(state.data.projects[0]?.planned_start)}</div><div><strong>Внедрение</strong>${date(state.data.projects[0]?.planned_start)} — ${date(state.data.projects[0]?.actual_end)}</div><div><strong>После внедрения</strong>С ${state.data.projects[0]?.actual_end ? date(new Date(Date.parse(state.data.projects[0].actual_end + 'T12:00:00+03:00') + 86400000).toISOString().slice(0, 10)) : 'завершения проекта'}</div></div>` +
    `<div class="kpis">${kpi('Повторная покупка · 60 дней', pct(m.repeat), `База: ${m.eligible} сопоставимых передач`, { progress: m.repeat, tip: 'Положительная выручка после передачи среди клиентов с положительной базой, полными окнами и без соседних передач.' })}${kpi('Первый разговор', number(m.contactDays, 1), `${m.withoutContact} передач без разговора`, { unit: 'раб. дн.' })}${kpi('Полнота передачи', pct(m.complete), `Все 4 признака · n=${m.count}`, { progress: m.complete })}${kpi('Просроченные задачи', pct(m.overdue), `${sum(rows, 'overdue_tasks')} из ${sum(rows, 'due_tasks')} наступивших сроков`, { class: 'warning', tip: 'Отменённые задачи исключены. Поздняя выполненная попытка остаётся просроченной; разговор оценивается отдельно.' })}${kpi('Выручка после / до', pct(m.revenueRatio), `${m.matched} передач с контролем`, { tip: 'Суммы выручки в полных 60-дневных окнах для сопоставимых передач с подобранным контролем.' })}</div>` +
    (delta != null ? insight(`Повторная покупка: <strong>${pct(first.repeat)}</strong> до внедрения и <strong>${pct(last.repeat)}</strong> после — наблюдаемое различие <strong>${delta} п.п.</strong> Базы: ${first.eligible} и ${last.eligible}. Это сравнение синтетических когорт, не доказательство причинного эффекта.`) : insight('Для выбранных условий недостаточно полных окон в одной из стадий. Измените фильтры; отсутствующие значения показаны как «—».')) +
    `<div class="grid two">${panel('Как менялось качество передачи', 'По месяцу передачи · доли, не суммы процентов', lineChart('quality', labels, [
      { name: 'Полная передача', values: monthly.map(g => transferMetrics(g.rows).complete) },
      { name: 'Разговор в SLA', values: monthly.map(g => transferMetrics(g.rows).sla) },
      { name: 'Новый регламент', values: monthly.map(g => ratio(g.rows.filter(t => t.process_version === 'TO_BE').length, g.rows.length)) },
    ], percentLine({ markers: [{ date: state.data.projects[0]?.planned_start, label: 'Начало внедрения' }] })), 'Помесячно')}${panel('Переданные клиенты и контроль', 'Выручка после / до · одинаковые 60-дневные окна', horizontalBars([
      { label: 'Переданные клиенты', values: [cmp.revenueRatio] }, { label: 'Непереданные: контроль', values: [controlRatio] },
    ], { format: pct, series: ['Выручка к базе'], left: 200 }) + `<div class="split-stat"><span>Подобрано сравнений</span><strong>${number(cmp.matched)}</strong></div><div class="split-stat"><span>Выручка переданных до / после</span><strong style="font-size:12px">${currency(cmp.before)} / ${currency(cmp.after)}</strong></div>` + foot('Контроль того же региона и типа, ближайший по базовой выручке. Один контроль может использоваться повторно. Окна с соседними передачами исключены.'))}</div>` +
    `<div class="grid">${panel('До, во время и после внедрения', 'Календарная стадия передачи. Применённый регламент — отдельный признак.', `<div class="table-wrap"><table><thead><tr><th>Стадия</th><th>Передач</th><th>Новый регламент</th><th>Полнота</th><th>Разговор, раб. дн.</th><th>Покупка 60 дней</th><th>База покупки</th><th>Просрочка задач</th></tr></thead><tbody>${byPhase.map(g => `<tr><td><span class="mini-dot" style="background:${colors[phases.indexOf(g.key)]}"></span>${phaseNames[g.key]}</td><td>${number(g.rows.length)}</td><td>${pct(ratio(g.rows.filter(t => t.process_version === 'TO_BE').length, g.rows.length))}</td><td>${pct(g.m.complete)}</td><td>${number(g.m.contactDays, 1)}</td><td class="positive">${pct(g.m.repeat)}</td><td>${number(g.m.eligible)}</td><td>${pct(g.m.overdue)}</td></tr>`).join('')}</tbody></table></div>`)}</div>` +
    `<div class="grid">${panel('Где передача теряет полноту', 'Регион × месяц · наведите на ячейку, чтобы увидеть размер группы', heat)}</div>`;
}

function transferPage() {
  const rows = filterTransfers(state.data, state.filters), m = transferMetrics(rows);
  const reasons = sortedGroup(rows, 'transfer_reason');
  return `<div class="kpis four">${kpi('Передач', number(rows.length), `${new Set(rows.map(t => t.client_id)).size} уникальных клиентов`)}${kpi('Разговор в SLA', pct(m.sla), 'В знаменателе все выбранные передачи', { progress: m.sla })}${kpi('Нет разговора', number(m.withoutContact), 'Выполненная попытка не равна разговору', { class: m.withoutContact ? 'warning' : '' })}${kpi('Повторные передачи', number([...group(rows, 'client_id')].filter(g => g.rows.length > 1).length), 'Клиентов в выбранной группе')}</div>` +
    `<div class="grid equal">${panel('Распределение времени первого разговора', 'Рабочие дни · только состоявшиеся разговоры', boxplot(phases.map(p => ({ label: phaseNames[p], values: rows.filter(t => t.implementation_phase === p && t.contact_workdays != null).map(t => t.contact_workdays) }))) + foot('Коробка: Q1–Q3, линия: медиана, усы: минимум–максимум. Метод усов в Fast BI нужно сверить.'))}${panel('Нагрузка и задержка разговора', 'Каждая точка — передача, цвет — стадия; без разговора точки нет', scatter(rows.filter(t => t.contact_workdays != null).map(t => ({ x: t.manager_load, y: t.contact_workdays, color: colors[phases.indexOf(t.implementation_phase)], title: `${t.client_name} · ${date(t.transfer_date)}` })), { xLabel: 'Клиентов у нового менеджера на дату передачи', yLabel: 'Первый разговор, рабочие дни' }))}</div>` +
    `<div class="grid equal">${panel('Что не было передано', 'Доля положительных признаков исторического снимка', horizontalBars([['История клиента', 'history_complete'], ['Условия сотрудничества', 'terms_complete'], ['Проверка заказов', 'orders_checked'], ['Следующее действие', 'next_action_set']].map(([label, key]) => ({ label, values: [ratio(rows.filter(t => t[key] === true).length, rows.length)] })), { format: pct, left: 205 }))}${panel('Причины смены менеджера', 'Количество передач; это события, а не число уникальных клиентов', horizontalBars(reasons.map(g => ({ label: g.key, values: [g.rows.length] })), { left: 185 }))}</div>` +
    `<div class="grid">${panel('Реестр передач', 'Нажмите на клиента, чтобы открыть его продажи, передачи и задачи', table('transfers', transferColumns(), [...rows].sort((a, b) => b.transfer_date.localeCompare(a.transfer_date))))}</div>`;
}

function marginCases() {
  const all = visibleSales(true), end = state.filters.to, year = Number(end.slice(0, 4));
  const from = state.filters.from > `${year}-01-01` ? state.filters.from : `${year}-01-01`;
  const previousFrom = `${year - 1}${from.slice(4)}`, previousTo = `${year - 1}${end.slice(4)}`;
  const current = all.filter(s => s.shipment_date >= from && s.shipment_date <= end);
  const previous = all.filter(s => s.shipment_date >= previousFrom && s.shipment_date <= previousTo);
  const before = new Map(group(previous, 'client_id').map(g => [g.key, salesMetrics(g.rows)]));
  return { from, end, previousFrom, previousTo, rows: group(current, 'client_id').map(g => {
    const a = salesMetrics(g.rows), b = before.get(g.key);
    return b && b.revenue > 0 && a.revenue > b.revenue && a.profit < b.profit ? { client_id: g.key, client_name: labelClient(g.key), revenue_before: b.revenue, revenue_after: a.revenue, profit_before: b.profit, profit_after: a.profit } : null;
  }).filter(Boolean).sort((a, b) => (a.profit_after - a.profit_before) - (b.profit_after - b.profit_before)) };
}

function salesPage() {
  const rows = visibleSales(), m = salesMetrics(rows);
  const monthly = sortedGroup(rows, s => s.shipment_date.slice(0, 7));
  const categories = group(rows, s => products.get(s.product_id).category).map(g => ({ ...g, m: salesMetrics(g.rows) })).sort((a, b) => b.m.revenue - a.m.revenue);
  const top = group(rows, 'client_id').map(g => ({ client_id: g.key, client_name: labelClient(g.key), ...salesMetrics(g.rows) })).sort((a, b) => b.revenue - a.revenue).slice(0, 30);
  const productGroups = group(rows, 'product_id').map(g => {
    const gross = moneySum(g.rows, s => s.revenue + s.discount_amount), metrics = salesMetrics(g.rows);
    return { x: (ratio(moneySum(g.rows, 'discount_amount'), gross) || 0) * 100, y: (metrics.margin || 0) * 100, title: products.get(g.key).product_name };
  });
  const cases = marginCases();
  return `<div class="kpis">${kpi('Выручка', currency(m.revenue), 'После скидок, без НДС')}${kpi('Валовая прибыль', currency(m.profit), 'Выручка − себестоимость', { class: m.profit < 0 ? 'negative' : '' })}${kpi('Валовая рентабельность', pct(m.margin), 'Отношение сумм, не среднее строк')}${kpi('Отгрузок', number(m.shipments), `${number(m.orders)} заказов`) }${kpi('Покупающих клиентов', number(m.clients), 'Хотя бы одна отгрузка в периоде')}</div>` +
    `<div class="grid two">${panel('Выручка и валовая прибыль', 'По месяцу состоявшейся отгрузки · рубли', lineChart('sales', monthly.map(g => g.key + '-01'), [{ name: 'Выручка', values: monthly.map(g => salesMetrics(g.rows).revenue) }, { name: 'Валовая прибыль', color: colors[1], values: monthly.map(g => salesMetrics(g.rows).profit) }], chartOptions({ markers: [{ date: state.data.projects[0]?.planned_start, label: 'Начало внедрения' }] })))}${panel('Ассортимент: вклад в выручку', 'Товарные категории · рубли', horizontalBars(categories.map(g => ({ label: g.key, values: [g.m.revenue] })), { left: 180 }))}</div>` +
    `<div class="grid equal">${panel('Скидка и рентабельность по SKU', 'Каждая точка — товар. Проценты рассчитаны из сумм по его строкам.', scatter(productGroups, { xLabel: 'Скидка / сумма до скидки, %', yLabel: 'Валовая прибыль / выручка, %' }) + foot('Связь на графике сама по себе не доказывает причину изменения прибыли.'))}${panel('Крупнейшие клиенты по выручке', 'Первые 30 клиентов; ABC в карточке — на срез генератора', table('topclients', [{ label: 'Клиент', render: r => clientLink(r.client_id) }, { label: 'Выручка', render: r => currency(r.revenue) }, { label: 'Прибыль', render: r => currency(r.profit) }, { label: 'Рентабельность', render: r => pct(r.margin) }], top, { size: 6 }))}</div>` +
    `<div class="grid">${panel('Выручка растёт, прибыль падает', `${date(cases.from)}–${date(cases.end)} против тех же календарных дат предыдущего года. Порог: выручка выше, прибыль ниже; это наблюдение, не доказанная причина.`, table('margin', [{ label: 'Клиент', render: r => clientLink(r.client_id) }, { label: 'Выручка ранее', render: r => currency(r.revenue_before) }, { label: 'Выручка сейчас', render: r => currency(r.revenue_after) }, { label: 'Прибыль ранее', render: r => currency(r.profit_before) }, { label: 'Прибыль сейчас', render: r => `<span class="negative">${currency(r.profit_after)}</span>` }], cases.rows))}</div>`;
}

function dealsPage() {
  const rows = visibleDeals(), won = rows.filter(d => d.status === 'Успешно завершена'), lost = rows.filter(d => d.status === 'Проиграна');
  const closed = [...won, ...lost];
  const avgDays = mean(closed.map(d => (Date.parse(d.closed_at) - Date.parse(d.created_at)) / 86400000));
  const funnel = stages.map(stage => ({ stage, count: rows.filter(d => d.reached_stages?.includes(stage)).length }));
  const managerRows = group(rows, 'manager_id').map(g => {
    const w = g.rows.filter(d => d.status === 'Успешно завершена').length, l = g.rows.filter(d => d.status === 'Проиграна').length;
    return { manager: labelManager(g.key), total: g.rows.length, won: w, lost: l, conversion: ratio(w, w + l) };
  }).sort((a, b) => (b.conversion ?? -1) - (a.conversion ?? -1));
  return `<div class="kpis four">${kpi('Возможностей продажи', number(rows.length), 'По дате создания сделки')}${kpi('Успешно завершены', number(won.length), `${lost.length} проиграны`)}${kpi('Конверсия закрытых', pct(ratio(won.length, closed.length)), `База: ${closed.length} закрытых, открытые исключены`)}${kpi('Средний цикл закрытия', number(avgDays, 1), 'Только закрытые сделки', { unit: 'кал. дн.' })}</div>` +
    `<div class="grid equal">${panel('Прохождение этапов', 'Уникальные сделки одной когорты по истории входа, повторный вход не удваивает число', funnel.map((s, i) => `<div class="stage-row"><span class="stage-label">${esc(s.stage)}</span><div class="stage-track"><i style="width:${ratio(s.count, funnel[0].count) * 100 || 0}%;background:${colors[i]}">${pct(ratio(s.count, funnel[0].count))}</i></div><span class="stage-count">${number(s.count)}</span></div>`).join('') + foot('Достижение этапа «Подтверждённый заказ» не гарантирует отгрузку. Количество на текущих этапах не используется как конверсия.'))}${panel('Почему сделки проиграны', 'Текстовые причины по закрытым проигранным сделкам', horizontalBars(group(lost, 'loss_reason').sort((a, b) => b.rows.length - a.rows.length).map(g => ({ label: g.key || 'Не указана', values: [g.rows.length] })), { left: 220 }))}</div>` +
    `<div class="grid">${panel('Результаты по ответственным за сделки', 'Открытые сделки остаются в количестве, но не в знаменателе конверсии', table('dealmanagers', [{ label: 'Менеджер', key: 'manager' }, { label: 'Сделок', key: 'total' }, { label: 'Успешно', key: 'won' }, { label: 'Проиграно', key: 'lost' }, { label: 'Конверсия закрытых', render: r => pct(r.conversion) }], managerRows))}</div>`;
}

function clientsPage() {
  const f = state.filters;
  const filtered = state.data.clients.filter(c => (!f.region || c.region === f.region) && (!f.type || c.client_type === f.type));
  const byClient = new Map(group(visibleSales(), 'client_id').map(g => [g.key, salesMetrics(g.rows)]));
  const rows = filtered.map(c => ({ ...c, revenue: byClient.get(c.client_id)?.revenue || 0, profit: byClient.get(c.client_id)?.profit || 0, mismatch: c.abc_class !== c.crm_abc_class }));
  const noTransfers = new Set(state.data.transfers.map(t => t.client_id));
  return `<div class="kpis four">${kpi('B2B-клиентов', number(rows.length), 'Включая клиентов без покупок')}${kpi('Непереданных клиентов', number(rows.filter(c => !noTransfers.has(c.client_id)).length), 'Ни одной передачи за всю историю')}${kpi('Расхождения ABC / CRM', number(rows.filter(c => c.mismatch).length), 'Последние записи на срез генератора', { class: 'warning' })}${kpi('Без продаж в периоде', number(rows.filter(c => !c.revenue).length), 'Нулевая выручка по выбранным датам')}</div>` +
    `<div class="grid equal">${panel('Расчётный ABC портфеля', 'Последний месячный расчёт не позже среза. N — нет продаж в расчётном окне.', donut(['A', 'B', 'C', 'N'].map(c => ({ label: c, value: rows.filter(r => r.abc_class === c).length }))))}${panel('Типы клиентов', 'Юридическая форма и канал продаж — отдельные признаки', horizontalBars(group(rows, 'client_type').map(g => ({ label: g.key, values: [g.rows.length] })), { left: 185 }) + foot('ABC — по выручке за предыдущие 12 месяцев, а не фиксированные 20% клиентов. В начале истории окно неполное.'))}</div>` +
    `<div class="grid">${panel('Реестр клиентов', 'Нажмите название для просмотра истории. Выручка — в выбранном периоде, классы — на срез.', table('clients', [
      { label: 'Клиент', render: c => `${clientLink(c.client_id)}<span class="cell-note">№ ${c.client_id} · с ${date(c.start_date)}</span>` }, { label: 'Тип / регион', render: c => `${esc(c.client_type)}<span class="cell-note">${esc(c.region)}</span>` },
      { label: 'Ответственный на срез', render: c => esc(labelManager(c.current_manager_id)) }, { label: 'Расчётный / CRM', render: c => `${badge(c.abc_class || '—', 'green')} / ${badge(c.crm_abc_class || '—', c.mismatch ? 'orange' : '')}<span class="cell-note">Расчёт ${date(c.abc_calculation_date)}</span>` },
      { label: 'Выручка', render: c => currency(c.revenue) }, { label: 'Прибыль', render: c => currency(c.profit) },
    ], rows.sort((a, b) => b.revenue - a.revenue)))}</div>`;
}

function issuesPage() {
  const rows = filterTransfers(state.data, state.filters), issues = detectIssues(rows);
  const counts = group(issues.flatMap(t => t.reasons.map(reason => ({ reason }))), 'reason').sort((a, b) => b.rows.length - a.rows.length);
  if (state.reason && !counts.some(g => g.key === state.reason)) state.reason = '';
  const shown = state.reason ? issues.filter(t => t.reasons.includes(state.reason)) : issues;
  const ids = new Set(rows.map(t => t.transfer_id));
  let tasks = state.data.tasks.filter(t => ids.has(t.transfer_id));
  if (state.taskStatus) tasks = tasks.filter(t => t.status === state.taskStatus);
  const open = state.data.tasks.filter(t => ids.has(t.transfer_id) && t.status === 'Открыта');
  return `<div class="kpis four">${kpi('Передач с наблюдениями', number(issues.length), `Из ${rows.length} выбранных передач`, { class: 'warning' })}${kpi('Без назначенной задачи', number(rows.filter(t => !t.task_count).length), 'Отсутствие действия видно в данных')}${kpi('Открытых задач', number(open.length), 'Существующие записи contact_tasks')}${kpi('Неудачных попыток', number(state.data.tasks.filter(t => ids.has(t.transfer_id) && t.status === 'Выполнена' && !t.contact_at).length), 'Задача выполнена, разговора нет')}</div>` +
    insight('Наблюдения рассчитываются из передач, задач и продаж. <strong>Журнал заложенных сценариев не используется.</strong> Неполнота или падение выручки требуют проверки; сами по себе они не устанавливают причину или вину сотрудника.') +
    `<div class="grid">${panel('Передачи для разбора', 'Порог снижения выручки — более 20% в сопоставимых окнах. Одно событие может иметь несколько признаков.', `<div class="buttons"><button class="chip ${!state.reason ? 'active' : ''}" data-reason="">Все</button>${counts.map(g => `<button class="chip ${state.reason === g.key ? 'active' : ''}" data-reason="${esc(g.key)}">${esc(g.key)} · ${g.rows.length}</button>`).join('')}</div>` + table('issues', [
      { label: 'Клиент', render: t => `${clientLink(t.client_id)}<span class="cell-note">Передача № ${t.transfer_id} · ${date(t.transfer_date)}</span>` },
      { label: 'Ответственный', render: t => esc(labelManager(t.new_manager_id)) }, { label: 'Наблюдаемые признаки', render: t => t.reasons.map(r => badge(r, 'orange')).join(' ') },
      { label: 'До / после, 60 дней', render: t => comparable(t) ? `${currency(t.revenue_before)} / ${currency(t.revenue_after)}` : '<span class="muted">Неполное / пересекающееся окно</span>' },
    ], shown))}</div>` +
    `<div class="grid">${panel('Задачи на контакт из БД', 'Фильтры относятся к дате и признакам связанной передачи; обычные задачи без transfer_id здесь не показаны.', `<div class="buttons">${['', 'Открыта', 'Выполнена', 'Отменена'].map(s => `<button class="chip ${state.taskStatus === s ? 'active' : ''}" data-task-status="${esc(s)}">${s || 'Все статусы'}</button>`).join('')}</div>` + table('tasks', [
      { label: 'Задача / клиент', render: t => `${clientLink(t.client_id)}<span class="cell-note">№ ${t.task_id} · ${esc(t.task_type)}</span>` },
      { label: 'Срок', render: t => date(t.due_at) }, { label: 'Статус', render: t => badge(t.status, t.status === 'Открыта' ? 'orange' : t.status === 'Выполнена' ? 'green' : '') },
      { label: 'Выполнение / разговор', render: t => `${date(t.completed_at)} / ${date(t.contact_at)}` }, { label: 'Результат', render: t => `<span style="white-space:normal;display:block;min-width:180px;max-width:350px">${esc(t.result || 'Не записан')}</span>` },
    ], tasks))}</div>` + foot('Для учебного задания нужно отдельно создать доски и управленческие задачи в Business Scanner. Этот экран не выдаёт записи contact_tasks за такие доски.');
}

function evmPage() {
  const dates = [...new Set(state.data.evm.map(e => e.report_date))].sort();
  const selected = dates.filter(d => d <= (state.evmDate || state.data.meta.cutoff_date)).at(-1);
  const current = state.data.evm.filter(e => e.report_date === selected), m = evmMetrics(current);
  const series = sortedGroup(state.data.evm.filter(e => e.report_date <= (selected || '')), 'report_date').map(g => ({ date: g.key, ...evmMetrics(g.rows) }));
  const project = state.data.projects[0];
  const cutoff = selected || state.evmDate || state.data.meta.cutoff_date;
  const datesTotal = (Date.parse((project.actual_end || project.planned_end) + 'T12:00:00Z') - Date.parse(project.planned_start + 'T12:00:00Z')) / 86400000 + 1;
  const pos = d => Math.max(0, (Date.parse(d + 'T12:00:00Z') - Date.parse(project.planned_start + 'T12:00:00Z')) / 86400000 / datesTotal * 100);
  const length = (a, b) => Math.max(.6, (Date.parse(b + 'T12:00:00Z') - Date.parse(a + 'T12:00:00Z') + 86400000) / 86400000 / datesTotal * 100);
  const gantt = state.data.packages.map(w => {
    const knownStart = w.actual_start && w.actual_start <= cutoff ? w.actual_start : null;
    const knownEnd = w.actual_end && w.actual_end <= cutoff ? w.actual_end : null;
    return `<div class="gantt-row"><span>${esc(w.package_name)}</span><div class="gantt-track"><i class="gantt-bar" style="left:${pos(w.planned_start)}%;width:${length(w.planned_start, w.planned_end)}%" title="План: ${date(w.planned_start)}–${date(w.planned_end)}"></i>${knownStart ? `<i class="gantt-bar actual ${knownEnd && knownEnd > w.planned_end ? 'late' : ''}" style="left:${pos(knownStart)}%;width:${length(knownStart, knownEnd || cutoff)}%" title="Факт на дату: ${date(knownStart)}–${knownEnd ? date(knownEnd) : 'ещё не принят'}"></i>` : ''}</div><span>${knownEnd ? 'Принят' : knownStart ? 'В работе' : 'Не начат'}</span></div>`;
  }).join('');
  const daysLate = project.actual_end && project.actual_end <= cutoff ? Math.round((Date.parse(project.actual_end) - Date.parse(project.planned_end)) / 86400000) : null;
  return `<div class="panel" style="margin-bottom:18px"><div class="panel-head"><div><h2>${esc(project.project_name)}</h2><div class="subtitle" style="margin-bottom:0">Снимки накопительные. Фильтры клиентов к затратам внедрения не применяются.</div></div><div class="field" style="min-width:180px"><label for="evm-date">На дату</label><input class="select" id="evm-date" type="date" min="${dates[0] || project.planned_start}" max="${state.data.meta.cutoff_date}" value="${state.evmDate || state.data.meta.cutoff_date}"></div></div><p class="footnote">Использован последний общий снимок не позже выбранной даты: <strong>${date(selected)}</strong>. Плановый финиш ${date(project.planned_end)}${project.actual_end && project.actual_end <= cutoff ? ` · Фактический финиш ${date(project.actual_end)}` : ''}.</p></div>` +
    `<div class="kpis">${kpi('Бюджет проекта · BAC', current.length ? currency(m.bac) : '—', 'Исходный план, без подгонки под факт')}${kpi('Плановая стоимость · PV', current.length ? currency(m.pv) : '—', 'Бюджет плановых работ к дате')}${kpi('Освоенный объём · EV', current.length ? currency(m.ev) : '—', 'Бюджетная стоимость принятого')}${kpi('Фактические затраты · AC', current.length ? currency(m.ac) : '—', 'Накопленные расходы')}${kpi('Отклонение стоимости · CV', current.length ? currency(m.cv) : '—', 'EV − AC', { class: m.cv < 0 ? 'negative' : 'positive' })}</div>` +
    `<div class="grid equal">${panel('Три стороны выполнения проекта', 'PV / EV / AC · одна шкала в рублях', lineChart('evm', series.map(r => r.date), [{ name: 'PV · план', color: colors[1], values: series.map(r => r.pv) }, { name: 'EV · выполнено', color: colors[0], values: series.map(r => r.ev) }, { name: 'AC · расходы', color: colors[2], values: series.map(r => r.ac) }], chartOptions({ markers: [{ date: project.planned_end, label: 'Плановый финиш' }] })))}${panel('Эффективность затрат и выполнения плана', 'CPI = EV / AC; SPI = EV / PV. При нулевом знаменателе значения нет.', lineChart('indices', series.map(r => r.date), [{ name: 'CPI', values: series.map(r => r.cpi) }, { name: 'SPI', color: colors[1], values: series.map(r => r.spi) }, { name: 'Ориентир 1', color: '#c5cbbb', values: series.map(() => 1) }], chartOptions({ format: v => number(v, 2) })))}</div>` +
    `<div class="kpis four">${kpi('CPI', number(m.cpi, 2), 'Меньше 1 — неблагоприятно', { class: m.cpi != null && m.cpi < 1 ? 'warning' : '' })}${kpi('SPI', number(m.spi, 2), 'После завершения возвращается к 1')}${kpi('Прогноз итоговых затрат', currency(m.eac), 'EAC = BAC / CPI при сохранении эффективности')}${kpi('Задержка завершения', daysLate == null ? '—' : `${daysLate > 0 ? '+' : ''}${daysLate}`, daysLate == null ? 'Фактический финиш ещё не наступил' : 'Календарных дней относительно плана', { unit: daysLate == null ? '' : 'дн.', class: daysLate > 0 ? 'warning' : '' })}</div>` +
    `<div class="grid equal">${panel('Сроки этапов: план и факт', 'Сверху — baseline, снизу — факт, известный на выбранную дату', gantt + `<div class="legend"><span><i class="dot" style="background:#c4d4c6"></i> План</span><span><i class="dot" style="background:#6db88c"></i> Факт</span><span><i class="dot" style="background:#d9a165"></i> Завершён позже плана</span></div>`)}${panel('Бюджет и затраты по этапам', `Один общий снимок: ${date(selected)}`, horizontalBars(current.map(e => ({ label: e.package_name, values: [e.budget, e.actual_cost] })), { series: ['Бюджет', 'Затраты'], colors: [colors[1], colors[2]], left: 160 }))}</div>` +
    `<div class="grid">${panel('Этапы и критерии приёмки', 'Прогресс — доля принятых результатов, не доля потраченных денег', table('packages', [
      { label: 'Этап', render: w => `${esc(w.package_name)}<span class="cell-note">${esc(w.acceptance_criterion)}</span>` }, { label: 'План', render: w => `${date(w.planned_start)}–${date(w.planned_end)}` },
      { label: 'Факт на дату', render: w => w.actual_start && w.actual_start <= cutoff ? `${date(w.actual_start)}–${w.actual_end && w.actual_end <= cutoff ? date(w.actual_end) : 'в работе'}` : 'Не начат' },
      { label: 'Бюджет', render: w => currency(w.budget) }, { label: 'Принято', render: w => pct(current.find(e => e.package_id === w.package_id)?.completed_fraction ?? null) },
      { label: 'Затраты', render: w => currency(current.find(e => e.package_id === w.package_id)?.actual_cost ?? null) },
    ], state.data.packages))}</div>` + foot('SPI после завершения не показывает опоздание: сравнивайте даты отдельно. EAC — прогноз с допущением. Приёмка, задержки и затраты синтетические; плановые 16 недель и 2 млн ₽ взяты из презентации.');
}

function methodPage() {
  const meta = state.data.meta;
  const requirements = [
    ['Текущий и целевой процессы', 'Сохранены оригинальные схемы AS-IS / TO-BE и постановка гипотезы.', true],
    ['Подготовка датасета', `PostgreSQL, генератор ${meta.generator_version}, seed ${meta.seed}; описание структуры и кода — в репозитории.`, true],
    ['Модель отчёта и аналитические разрезы', 'Передачи, контакты, выручка, воронка, ABC, регионы, менеджеры и освоенный объём.', true],
    ['Поиск аномалий', 'Наблюдаемые признаки рассчитаны из предметных таблиц; доступны конкретные клиенты и задачи.', true],
    ['Загрузка и публикация в Fast BI', 'Этот локальный сайт — образец. Подключение источников, снимки интерфейса и публикацию нужно выполнить в Fast BI.', false],
    ['Доски Business Scanner', 'Контактные задачи из БД показаны, но реальные доски, ответственные из команды и сроки нужно назначить в Business Scanner.', false],
    ['Корректировка процесса и ТЗ', 'Схемы и результаты доступны; окончательные изменения и ТЗ нужно обосновать в учебном отчёте.', false],
    ['Маркетинговая статья', 'Можно выгрузить черновик на фактических показателях этого датасета. Итоговый текст требует редакции команды.', false],
  ];
  return insight('Гипотеза проекта: при передаче теряются договорённости и даты закупок, задерживается первый контакт и снижаются повторные продажи. Данные синтетические; наблюдаемое улучшение не доказывает эффект в реальной компании.') +
    `<div class="grid equal">${panel('Откуда берутся цифры', 'Чтение локальной PostgreSQL, без сторонних или демонстрационных значений', `<div class="flow"><span>PostgreSQL</span><b>→</b><span>SQL · только чтение</span><b>→</b><span>Локальный API</span><b>→</b><span>Дашборд</span></div><div class="prose"><p>Одна транзакция REPEATABLE READ обеспечивает согласованный срез. API кэширует его до 30 секунд; кнопка обновления читает БД заново. Бизнес-таблицы не изменяются, новые витрины не создаются.</p><p>Служебный журнал generator_anomalies не читается. generator_runs используется только для периода, среза и версии данных.</p></div><div class="buttons"><a class="button" href="/source.sql" download="dashboard.sql">↓ SQL API для аудита</a><a class="button" href="/guide.md" download="FAST_BI_MIGRATION.md">↓ Перенос в Fast BI</a><button class="button" id="download-article">↓ Черновик статьи</button></div>`)}${panel('Паспорт датасета', 'Фактические значения из БД, не зависят от фильтров отчёта', Object.entries(meta.counts).map(([key, value]) => `<div class="split-stat"><span>${esc(({ clients: 'Клиентов', managers: 'Менеджеров', products: 'Товаров', transfers: 'Передач', tasks: 'Контактных задач', deals: 'Сделок', sales: 'Строк отгрузки' })[key] || key)}</span><strong>${number(value)}</strong></div>`).join(''))}</div>` +
    `<div class="grid">${panel('Что покрывает прототип', 'Полностью выполнить задание одним локальным сайтом невозможно: внешние действия отмечены отдельно.', requirements.map(([title, detail, done]) => `<div class="coverage"><span class="coverage-symbol ${done ? '' : 'pending'}">${done ? '✓' : '○'}</span><div><strong>${title}</strong><p>${detail}</p></div>${badge(done ? 'В прототипе' : 'Отдельный этап', done ? 'green' : 'orange')}</div>`).join(''))}</div>` +
    `<div class="grid equal">${panel('AS-IS · текущая передача', 'Уход / переход → список клиентов → смена ответственного → приём без обязательной проверки', '<img class="process-image" data-image="/as-is.png" src="/as-is.png" alt="Схема AS-IS передачи B2B-клиентов">')}${panel('TO-BE · целевая передача', 'Подготовка истории → нагрузка → проверка → исправление → действие → подтверждение', '<img class="process-image" data-image="/to-be.png" src="/to-be.png" alt="Схема TO-BE передачи B2B-клиентов">')}</div>` +
    `<div class="grid equal">${panel('Формулы KPI передачи', 'Одинаковая логика для сайта и переноса в Fast BI', `<div class="prose"><ul><li><strong>Полнота:</strong> все четыре признака true / все передачи.</li><li><strong>Первый разговор:</strong> минимальный contact_at; рабочие дни из calendar. Отсутствующие разговоры не заменяются нулём.</li><li><strong>SLA:</strong> первый разговор не позже 18:00 второго рабочего дня / все передачи.</li><li><strong>Просрочка задачи:</strong> наступивший срок, не отменена и завершена позже срока либо не завершена. Попытка и разговор — разные события.</li><li><strong>Повторная покупка:</strong> положительная выручка после передачи среди клиентов с положительной базой в предыдущие 60 дней, полными окнами и без других передач в пределах ±60 дней.</li><li><strong>Выручка к базе:</strong> отношение сумм после / до по полным окнам; используется подвыборка с подобранным контролем.</li></ul></div>`)}${panel('Границы интерпретации', 'Допущения, которые нужно сохранить в учебном отчёте', `<div class="prose"><ul><li>Окна полуоткрытые: [t−60,t) и [t,t+60), по календарной дате отгрузки.</li><li>Контроль: непереданный клиент того же региона и типа с ближайшей базовой выручкой; допускается повторное использование.</li><li>Сезонность, скидки и изменение состава клиентов могут влиять на результат.</li><li>Расхождение ABC — сигнал проверки; CRM-класс может обновляться с задержкой.</li><li>В начале 2024 года ABC имеет неполные 12 месяцев продаж.</li><li>Ориентиры презентации не выдаются за достигнутые факты. KPI сайта пересчитываются из данных.</li><li>Регионы менеджеров не ограничивают закрепления территориально.</li></ul></div>`)}</div>`;
}

function render() {
  const p = pages[state.page] || pages.overview;
  $('breadcrumb').textContent = p[0];
  $('nav').innerHTML = Object.entries(pages).map(([key, page]) => `<button class="nav-item ${key === state.page ? 'active' : ''}" data-nav="${key}" title="${page[0]}" ${key === state.page ? 'aria-current="page"' : ''}><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" aria-hidden="true"><path d="${page[3]}"/></svg><span>${page[0]}</span></button>`).join('');
  if (!state.data) return;
  $('heading').innerHTML = `<div class="heading"><div><div class="eyebrow">СтройПартнёр / Команда 3</div><h1>${p[1]}</h1><p>${p[2]}</p></div><div class="heading-side"><strong>${date(state.data.meta.period_start)} — ${date(state.data.meta.cutoff_date)}</strong>Данные синтетические · срез ${date(state.data.meta.cutoff_date)}</div></div>`;
  renderFilters();
  tables.clear();
  const renderer = { overview, transfers: transferPage, sales: salesPage, deals: dealsPage, clients: clientsPage, issues: issuesPage, evm: evmPage, method: methodPage }[state.page];
  $('page').innerHTML = renderer();
  if (state.page === 'method') $('page').insertAdjacentHTML('beforeend', `<div class="grid">${panel('Готовые SQL-источники для Fast BI', 'Плоские SELECT/WITH, без изменения схемы. Не требуют копирования серверного JSON-пакета.', `<div class="buttons">${[['transfers', 'Передачи'], ['sales', 'Продажи'], ['deals', 'Сделки'], ['funnel', 'Воронка'], ['clients', 'Клиенты'], ['tasks', 'Задачи'], ['evm', 'Внедрение']].map(([key, label]) => `<a class="button" href="/sources/${key}.sql" download="${key}.sql">↓ ${label}</a>`).join('')}</div>`)}</div>`);
  const view = composeScreen($('page'), state.page, state.views[state.page]);
  $('page-tabs').innerHTML = views[state.page].map(item => `<button type="button" class="page-tab ${item.key === view.key ? 'active' : ''}" data-view="${item.key}" ${item.key === view.key ? 'aria-current="page"' : ''}>${esc(item.label)}</button>`).join('');
  $('footer').innerHTML = `<span>Только данные PostgreSQL · генератор ${esc(state.data.meta.generator_version)} · seed ${state.data.meta.seed} · срез ${date(state.data.meta.cutoff_date)}</span><span>Прочитано ${new Intl.DateTimeFormat('ru-RU', { dateStyle: 'short', timeStyle: 'short', timeZone: 'Europe/Moscow' }).format(new Date(state.data.meta.generated_at))} · локальный прототип для Fast BI</span>`;
}

async function load(force = false) {
  const button = $('refresh'); button.disabled = true; button.textContent = '↻ Читаем БД…';
  try {
    const res = await fetch('/api/data' + (force ? '?refresh=1' : ''));
    const data = await res.json();
    if (!res.ok) throw new Error(data.error || 'Ошибка запроса');
    if (!data.meta) throw new Error('Датасет не загружен');
    state.data = data;
    clients = new Map(data.clients.map(c => [c.client_id, c])); managers = new Map(data.managers.map(m => [m.manager_id, m]));
    products = new Map(data.products.map(p => [p.product_id, p])); deals = new Map(data.deals.map(d => [d.deal_id, d]));
    if (!state.evmDate) state.evmDate = data.projects[0]?.actual_end || data.meta.cutoff_date;
    if (!state.filters.from) resetFilters(false);
    $('source-state').textContent = 'БД подключена · только чтение'; $('source-state').classList.remove('failed');
    render();
    if (force) toast('Данные перечитаны из PostgreSQL');
  } catch (error) {
    $('source-state').textContent = 'Не удалось обновить БД'; $('source-state').classList.add('failed');
    if (!state.data) $('page').innerHTML = `<div class="error"><h2>Данные недоступны</h2><p>${esc(error.message)}</p><p>Проверьте Docker Desktop, контейнер postgres и завершённый запуск генератора. Демонстрационные данные не подставляются.</p><button class="button" id="retry">Повторить</button></div>`;
    else toast('Обновление не выполнено. На экране прежний срез: ' + error.message);
  } finally { button.disabled = false; button.textContent = '↻ Обновить из БД'; }
}

function resetFilters(redraw = true) {
  state.filters = { from: state.data.meta.period_start, to: state.data.meta.cutoff_date, region: '', type: '', manager: '', phase: '', process: '', abc: '' };
  state.tablePages = {};
  state.reason = ''; state.taskStatus = '';
  if (redraw) render();
}

function toast(text) { $('toast').textContent = text; $('toast').classList.add('visible'); clearTimeout(toast.timer); toast.timer = setTimeout(() => $('toast').classList.remove('visible'), 5000); }
function download(name, text, type = 'text/plain;charset=utf-8') {
  const url = URL.createObjectURL(new Blob([text], { type }));
  const a = document.createElement('a'); a.href = url; a.download = name; a.click(); setTimeout(() => URL.revokeObjectURL(url), 1000);
}

function clientDetail(id) {
  const c = clients.get(id);
  if (!c) return;
  const sales = state.data.sales.filter(s => s.client_id === id), tm = state.data.transfers.filter(t => t.client_id === id);
  const tasks = state.data.tasks.filter(t => t.client_id === id), m = salesMetrics(sales), monthly = sortedGroup(sales, s => s.shipment_date.slice(0, 7));
  $('detail-content').innerHTML = `<div class="eyebrow">Карточка клиента / № ${id}</div><h2>${esc(c.client_name)}</h2><p class="muted">${esc(c.client_type)} · ${esc(c.region)} · ${esc(c.sales_channel)} · с ${date(c.start_date)}</p><div class="scope-note">История целиком за период генератора, независимо от фильтров страницы. Ответственный на срез: ${esc(labelManager(c.current_manager_id))}.</div><div class="kpis four">${kpi('Выручка', currency(m.revenue), 'Вся история отгрузок')}${kpi('Прибыль', currency(m.profit), 'Вся история отгрузок')}${kpi('Передач', number(tm.length), `${tasks.length} задач на контакт`)}${kpi('ABC / CRM', `${c.abc_class || '—'} / ${c.crm_abc_class || '—'}`, `Расчёт ${date(c.abc_calculation_date)}`)}</div>${lineChart('clientdetail', monthly.map(g => g.key + '-01'), [{ name: 'Выручка', values: monthly.map(g => moneySum(g.rows, 'revenue')) }], { hidden: state.hidden })}<h3 style="margin-top:22px">История передач</h3><div class="table-wrap"><table><thead><tr><th>Дата</th><th>От кого → кому</th><th>Регламент</th><th>Разговор</th><th>До / после, 60 дн.</th></tr></thead><tbody>${tm.map(t => `<tr><td>${date(t.transfer_date)}</td><td>${esc(labelManager(t.old_manager_id))}<span class="cell-note">→ ${esc(labelManager(t.new_manager_id))}</span></td><td>${esc(processNames[t.process_version])}</td><td>${t.contact_workdays == null ? 'Нет разговора' : number(t.contact_workdays) + ' раб. дн.'}</td><td>${currency(t.revenue_before)} / ${currency(t.revenue_after)}${!comparable(t) ? '<span class="cell-note">Окно не используется для сравнения</span>' : ''}</td></tr>`).join('') || '<tr><td colspan="5">Передач не было — клиент контрольной группы</td></tr>'}</tbody></table></div><h3 style="margin-top:22px">Задачи на контакт</h3><div class="table-wrap"><table><thead><tr><th>Срок</th><th>Статус</th><th>Разговор</th><th>Результат</th></tr></thead><tbody>${tasks.map(t => `<tr><td>${date(t.due_at)}</td><td>${esc(t.status)}</td><td>${date(t.contact_at)}</td><td style="white-space:normal">${esc(t.result || 'Не записан')}</td></tr>`).join('') || '<tr><td colspan="4">Контактных задач нет</td></tr>'}</tbody></table></div>`;
  if (!$('detail').open) $('detail').showModal();
}

function article() {
  const all = state.data.transfers, old = transferMetrics(all.filter(t => t.implementation_phase === 'AS_IS')), after = transferMetrics(all.filter(t => t.implementation_phase === 'TO_BE'));
  download('СтройПартнёр-черновик-статьи.md', `# Как увидеть потери при передаче B2B-клиентов\n\nЧерновик для редакции команды. Источник: локальная PostgreSQL, генератор ${state.data.meta.generator_version}, seed ${state.data.meta.seed}, срез ${state.data.meta.cutoff_date}. Все данные синтетические.\n\n## Задача\n\nНа примере вымышленного дистрибьютора «СтройПартнёр» исследуется гипотеза о связи неполной передачи клиента, задержки контакта и повторных продаж. Общая выручка может скрывать изменения у переданных клиентов.\n\n## Инструменты\n\nKotlin/JVM, PostgreSQL, Liquibase, Spring/Hibernate; локальный прототип использует Node.js, SQL и SVG. Перенос и публикация отчёта в Fast BI — отдельный этап, пока не выполненный этим сайтом.\n\n## Наблюдения в текущем датасете\n\nДо внедрения повторная покупка за 60 дней составила ${pct(old.repeat)} (база ${old.eligible}), после — ${pct(after.repeat)} (база ${after.eligible}). Полнота передачи: ${pct(old.complete)} и ${pct(after.complete)}. Среднее время первого состоявшегося разговора: ${number(old.contactDays, 1)} и ${number(after.contactDays, 1)} рабочих дней. Без разговора осталось ${old.withoutContact} и ${after.withoutContact} передач соответственно.\n\nЭто наблюдаемые различия синтетических когорт, не доказательство реального причинного эффекта. Вероятности нового процесса заложены в модель; сезонность, скидки, состав клиентов и повторные передачи требуют отдельного учёта.\n\n## Следующие шаги\n\nПроверить показатели в опубликованном Fast BI, создать доски и задачи Business Scanner с ответственными и сроками, обосновать изменения процесса и подготовить ТЗ на расширенную аналитику.\n`);
}

document.addEventListener('click', event => {
  const target = event.target.closest('button,[data-image]'); if (!target) return;
  if (target.dataset.nav) { location.hash = target.dataset.nav; return; }
  if (target.dataset.view) { location.hash = state.page + '/' + target.dataset.view; return; }
  if (target.id === 'close-filters') { document.querySelector('#filter-details').open = false; return; }
  if (target.id === 'refresh' || target.id === 'retry') { load(true); return; }
  if (target.id === 'reset-filters') { resetFilters(); return; }
  if (target.dataset.client) { clientDetail(Number(target.dataset.client)); return; }
  if (target.id === 'close-detail') { $('detail').close(); return; }
  if (target.dataset.image) { $('detail-content').innerHTML = `<img style="width:100%" src="${target.dataset.image}" alt="Схема процесса">`; $('detail').showModal(); return; }
  if (target.dataset.legend) {
    if (state.hidden.has(target.dataset.legend)) state.hidden.delete(target.dataset.legend); else state.hidden.add(target.dataset.legend);
    if (target.dataset.legend.startsWith('clientdetail|') && $('detail').open) { const id = Number($('detail-content .eyebrow')?.textContent.split('№ ')[1]); clientDetail(id); } else render();
    return;
  }
  if ('reason' in target.dataset) { state.reason = target.dataset.reason; state.tablePages.issues = 0; render(); return; }
  if ('taskStatus' in target.dataset) { state.taskStatus = target.dataset.taskStatus; state.tablePages.tasks = 0; render(); return; }
  if (target.dataset.pageTable) { const id = target.dataset.pageTable; state.tablePages[id] = Math.max(0, (state.tablePages[id] || 0) + Number(target.dataset.step)); render(); return; }
  if (target.dataset.export) {
    const record = tables.get(target.dataset.export); if (!record?.rows.length) return toast('Нет строк для выгрузки');
    const keys = [...new Set(record.rows.flatMap(r => Object.keys(r)))];
    const cell = value => { let text = value == null ? '' : typeof value === 'object' ? JSON.stringify(value) : String(value); if (typeof value === 'string' && /^[=+@-]/.test(text)) text = "'" + text; return '"' + text.replaceAll('"', '""') + '"'; };
    download(target.dataset.export + '.csv', '\ufeff' + [keys.map(cell).join(';'), ...record.rows.map(r => keys.map(k => cell(r[k])).join(';'))].join('\r\n'), 'text/csv;charset=utf-8');
    return;
  }
  if (target.id === 'download-article') article();
});
document.addEventListener('change', event => {
  const el = event.target;
  if (el.dataset.filter) {
    const key = el.dataset.filter, previous = state.filters[key]; state.filters[key] = el.value;
    if (state.filters.from > state.filters.to) { state.filters[key] = previous; el.value = previous; toast('Начало периода должно быть не позже конца'); return; }
    state.tablePages = {}; render();
  }
  if (el.id === 'evm-date') { state.evmDate = el.value; render(); }
});
let searchTimer;
document.addEventListener('input', event => {
  const el = event.target; if (!el.dataset.search) return;
  clearTimeout(searchTimer); const id = el.dataset.search, value = el.value, caret = el.selectionStart;
  searchTimer = setTimeout(() => { state.queries[id] = value; state.tablePages[id] = 0; render(); const field = document.querySelector(`[data-search="${id}"]`); field?.focus(); try { field?.setSelectionRange(caret, caret); } catch {} }, 160);
});
$('detail').addEventListener('click', event => { if (event.target === $('detail')) $('detail').close(); });
function readRoute() {
  const [key, view] = location.hash.slice(1).split('/');
  state.page = pages[key] ? key : 'overview';
  if (view) state.views[state.page] = activeView(state.page, view).key;
}
window.addEventListener('hashchange', () => { readRoute(); state.tablePages = {}; render(); window.scrollTo({ top: 0 }); });
document.addEventListener('pointerdown', event => { if (!event.target.closest('#filters')) { const details = document.querySelector('#filter-details'); if (details) details.open = false; } });
document.addEventListener('keydown', event => { if (event.key === 'Escape') { const details = document.querySelector('#filter-details'); if (details) details.open = false; } });
let resizeTimer;
window.addEventListener('resize', () => { clearTimeout(resizeTimer); resizeTimer = setTimeout(() => { if (state.data && !$('detail').open) render(); }, 150); });
readRoute();
render(); load();
