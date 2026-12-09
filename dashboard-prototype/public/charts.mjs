export const colors = ['#448965', '#7fa0c1', '#d6a15e', '#a78cae', '#8fbab0', '#c57c72'];
export const esc = value => String(value ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
export const compact = n => n == null ? '—' : new Intl.NumberFormat('ru-RU', { notation: 'compact', maximumFractionDigits: 1 }).format(n);
export const number = (n, digits = 0) => n == null || !Number.isFinite(n) ? '—' : new Intl.NumberFormat('ru-RU', { maximumFractionDigits: digits, minimumFractionDigits: digits }).format(n);
export const pct = n => n == null ? '—' : `${number(n * 100, 1)}%`;
export const date = value => value ? new Intl.DateTimeFormat('ru-RU', { day: '2-digit', month: '2-digit', year: 'numeric', timeZone: 'Europe/Moscow' }).format(new Date(value.length === 10 ? value + 'T12:00:00+03:00' : value)) : '—';
export const month = value => new Intl.DateTimeFormat('ru-RU', { month: 'short', year: '2-digit', timeZone: 'Europe/Moscow' }).format(new Date(value.slice(0, 7) + '-15T12:00:00+03:00')).replace(' г.', '');
const empty = () => '<div class="empty">Нет данных для выбранных условий</div>';
const legend = (id, series, hidden) => `<div class="legend">${series.map((s, i) => `<button type="button" data-legend="${esc(id)}|${esc(s.name)}" class="${hidden.has(id + '|' + s.name) ? 'off' : ''}" aria-pressed="${!hidden.has(id + '|' + s.name)}"><i class="dot" style="background:${s.color || colors[i % colors.length]}"></i>${esc(s.name)}</button>`).join('')}</div>`;

export function lineChart(id, labels, series, options = {}) {
  const hidden = options.hidden || new Set();
  const active = series.map((s, i) => ({ ...s, color: s.color || colors[i % colors.length] })).filter(s => !hidden.has(id + '|' + s.name));
  const values = active.flatMap(s => s.values).filter(Number.isFinite);
  if (!labels.length || !values.length) return empty() + legend(id, series, hidden);
  const W = 740, H = 260, L = 55, R = 18, T = 25, B = 39;
  const min = options.min ?? Math.min(0, ...values);
  const max = options.max ?? Math.max(1, ...values) * 1.12;
  const x = i => L + i / Math.max(1, labels.length - 1) * (W - L - R);
  const y = n => T + (max - n) / (max - min || 1) * (H - T - B);
  const fmt = options.format || compact;
  let svg = `<svg class="chart" viewBox="0 0 ${W} ${H}" role="img" aria-label="${esc(options.title || id)}">`;
  for (let i = 0; i <= 4; i++) {
    const val = min + (max - min) * i / 4;
    svg += `<line class="gridline" x1="${L}" x2="${W - R}" y1="${y(val)}" y2="${y(val)}"/><text x="${L - 10}" y="${y(val) + 3}" text-anchor="end">${esc(fmt(val))}</text>`;
  }
  const stride = Math.max(1, Math.ceil(labels.length / 8));
  labels.forEach((label, i) => {
    if (i % stride === 0 || i === labels.length - 1) svg += `<text x="${x(i)}" y="${H - 13}" text-anchor="middle" class="axis-label">${esc((options.label || month)(label))}</text>`;
  });
  for (const marker of options.markers || []) {
    if (marker.date < labels[0] || marker.date > labels.at(-1)) continue;
    const i = labels.findIndex(d => d >= marker.date);
    svg += `<line x1="${x(i)}" x2="${x(i)}" y1="${T}" y2="${H - B}" stroke="#c4ad7d" stroke-dasharray="4 5"/><text x="${Math.min(W - 120, x(i) + 5)}" y="${T - 9}" fill="#ae8f51">${esc(marker.label)}</text>`;
  }
  active.forEach(s => {
    let segment = [];
    const flush = () => { if (segment.length) svg += `<polyline points="${segment.join(' ')}" fill="none" stroke="${s.color}" stroke-width="2.4" stroke-linejoin="round"/>`; segment = []; };
    s.values.forEach((n, i) => { if (Number.isFinite(n)) segment.push(`${x(i)},${y(n)}`); else flush(); }); flush();
    s.values.forEach((n, i) => {
      if (Number.isFinite(n)) svg += `<circle class="plot-point" cx="${x(i)}" cy="${y(n)}" r="3" fill="${s.color}" stroke="white" stroke-width="1.5"><title>${esc(labels[i])} · ${esc(s.name)}: ${esc(fmt(n))}</title></circle>`;
    });
  });
  return svg + '</svg>' + legend(id, series, hidden);
}

export function horizontalBars(rows, options = {}) {
  if (!rows.length) return empty();
  const W = 660, L = options.left || 185, R = 70;
  const series = options.series || ['Значение'];
  const all = rows.flatMap(r => r.values).filter(Number.isFinite);
  const max = Math.max(1, ...all), min = Math.min(0, ...all);
  const x = value => L + (value - min) / (max - min) * (W - L - R);
  const rowH = series.length * 15 + 23, H = rows.length * rowH + 12;
  let html = `<svg class="chart" viewBox="0 0 ${W} ${H}" role="img" aria-label="${esc(options.title || 'Сравнение показателей')}">`;
  rows.forEach((r, i) => {
    const yy = i * rowH + 12;
    html += `<text x="0" y="${yy + 11}" fill="#57715e">${esc(r.label.length > 31 ? r.label.slice(0, 29) + '…' : r.label)}<title>${esc(r.label)}</title></text>`;
    r.values.forEach((n, j) => {
      if (n == null) return;
      const xx = Math.min(x(0), x(n)), width = Math.max(1, Math.abs(x(n) - x(0)));
      html += `<rect x="${xx}" y="${yy + j * 15}" width="${width}" height="10" rx="2" fill="${(options.colors || colors)[j % colors.length]}"><title>${esc(r.label)} · ${esc(series[j])}: ${esc((options.format || compact)(n))}</title></rect><text x="${Math.min(W - 50, x(n) + 8)}" y="${yy + j * 15 + 9}" class="axis-label">${esc((options.format || compact)(n))}</text>`;
    });
  });
  html += '</svg>';
  if (series.length > 1) html += `<div class="legend">${series.map((s, i) => `<span><i class="dot" style="background:${(options.colors || colors)[i]}"></i> ${esc(s)}</span>`).join('')}</div>`;
  return html;
}

export function scatter(points, options = {}) {
  const rows = points.filter(p => Number.isFinite(p.x) && Number.isFinite(p.y));
  if (!rows.length) return empty();
  const W = 680, H = 290, L = 48, B = 46, T = 22, R = 22;
  const minX = Math.min(0, ...rows.map(p => p.x)), maxX = Math.max(1, ...rows.map(p => p.x)) * 1.1;
  const minY = Math.min(0, ...rows.map(p => p.y)), maxY = Math.max(1, ...rows.map(p => p.y)) * 1.1;
  const x = v => L + (v - minX) / (maxX - minX) * (W - L - R);
  const y = v => T + (maxY - v) / (maxY - minY) * (H - T - B);
  let html = `<svg class="chart" viewBox="0 0 ${W} ${H}" role="img" aria-label="${esc(options.title || 'Точечная диаграмма')}">`;
  for (let i = 0; i <= 4; i++) {
    const a = minX + (maxX - minX) * i / 4, b = minY + (maxY - minY) * i / 4;
    html += `<line class="gridline" x1="${L}" x2="${W - R}" y1="${y(b)}" y2="${y(b)}"/><text x="${L - 8}" y="${y(b) + 3}" text-anchor="end">${esc(number(b, 0))}</text><text x="${x(a)}" y="${H - B + 17}" text-anchor="middle">${esc(number(a, 0))}</text>`;
  }
  for (const p of rows) html += `<circle class="plot-point" cx="${x(p.x)}" cy="${y(p.y)}" r="${p.radius || 3.5}" fill="${p.color || colors[0]}" fill-opacity=".55"><title>${esc(p.title)} · ${esc(options.xLabel)}: ${esc(number(p.x, 1))}; ${esc(options.yLabel)}: ${esc(number(p.y, 1))}</title></circle>`;
  html += `<text class="axis-label" x="${W / 2}" y="${H - 4}" text-anchor="middle">${esc(options.xLabel)}</text><text class="axis-label" x="${L}" y="12">${esc(options.yLabel)}</text></svg>`;
  return html;
}

export function boxplot(groups) {
  const used = groups.filter(g => g.values.length);
  if (!used.length) return empty();
  const W = 680, H = 250, L = 45, T = 20, B = 43;
  const max = Math.max(1, ...used.flatMap(g => g.values)) * 1.12;
  const y = v => T + (max - v) / max * (H - T - B);
  const q = (a, p) => { const i = (a.length - 1) * p, lo = Math.floor(i); return a[lo] + (a[Math.ceil(i)] - a[lo]) * (i - lo); };
  let html = `<svg class="chart" viewBox="0 0 ${W} ${H}" role="img" aria-label="Распределение времени разговора: минимум, квартили, медиана, максимум">`;
  for (let i = 0; i <= 4; i++) html += `<line class="gridline" x1="${L}" x2="${W - 15}" y1="${y(max * i / 4)}" y2="${y(max * i / 4)}"/><text x="${L - 9}" y="${y(max * i / 4) + 3}" text-anchor="end">${number(max * i / 4)}</text>`;
  used.forEach((g, i) => {
    const a = [...g.values].sort((a, b) => a - b), xx = L + (i + .5) * (W - L - 15) / used.length;
    const q1 = q(a, .25), med = q(a, .5), q3 = q(a, .75);
    const title = `${g.label}: n=${a.length}, мин=${a[0]}, Q1=${q1}, медиана=${med}, Q3=${q3}, макс=${a.at(-1)}`;
    html += `<g><title>${esc(title)}</title><line x1="${xx}" x2="${xx}" y1="${y(a[0])}" y2="${y(a.at(-1))}" stroke="${colors[i]}"/><line x1="${xx - 15}" x2="${xx + 15}" y1="${y(a[0])}" y2="${y(a[0])}" stroke="${colors[i]}"/><line x1="${xx - 15}" x2="${xx + 15}" y1="${y(a.at(-1))}" y2="${y(a.at(-1))}" stroke="${colors[i]}"/><rect x="${xx - 29}" y="${y(q3)}" width="58" height="${Math.max(1, y(q1) - y(q3))}" rx="3" fill="${colors[i]}" fill-opacity=".22" stroke="${colors[i]}"/><line x1="${xx - 29}" x2="${xx + 29}" y1="${y(med)}" y2="${y(med)}" stroke="${colors[i]}" stroke-width="2.5"/><text x="${xx}" y="${H - 16}" text-anchor="middle">${esc(g.label)}</text></g>`;
  });
  return html + '</svg>';
}

export function donut(rows) {
  const total = rows.reduce((n, r) => n + r.value, 0);
  if (!total) return empty();
  let offset = 0;
  const circles = rows.map((r, i) => {
    const dash = r.value / total * 314.159;
    const html = `<circle cx="90" cy="90" r="50" fill="none" stroke="${colors[i % colors.length]}" stroke-width="20" stroke-dasharray="${dash} ${314.159 - dash}" stroke-dashoffset="${-offset}" transform="rotate(-90 90 90)"><title>${esc(r.label)}: ${r.value} (${pct(r.value / total)})</title></circle>`;
    offset += dash;
    return html;
  }).join('');
  return `<div style="display:flex;align-items:center;gap:25px;flex-wrap:wrap"><svg width="180" height="180" viewBox="0 0 180 180" role="img" aria-label="Структура по категориям">${circles}<text x="90" y="89" text-anchor="middle" style="fill:#365d42;font:600 24px 'Segoe UI',sans-serif">${number(total)}</text><text x="90" y="108" text-anchor="middle" style="fill:#91a095;font:10px 'Segoe UI',sans-serif">всего</text></svg><div style="flex:1;min-width:100px">${rows.map((r, i) => `<div class="split-stat"><span><i class="mini-dot" style="background:${colors[i % colors.length]}"></i>${esc(r.label)}</span><strong>${number(r.value)}</strong></div>`).join('')}</div></div>`;
}
