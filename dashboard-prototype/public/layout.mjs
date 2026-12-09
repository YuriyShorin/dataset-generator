// Один аналитический вопрос на экран. Панели берутся из исходной страницы без изменения расчётов.
export const views = {
  overview: [
    { key: 'main', label: 'Главное', kpis: [0, [0, 1, 2, 3]], grids: [0] },
    { key: 'stages', label: 'Сравнение стадий', extras: ['timeline', 'insight'], grids: [1] },
    { key: 'regions', label: 'Регионы и месяцы', grids: [2] },
  ],
  transfers: [
    { key: 'contact', label: 'Контакт и нагрузка', kpis: [0], grids: [0] },
    { key: 'quality', label: 'Полнота и причины', kpis: [0], grids: [1] },
    { key: 'registry', label: 'Реестр передач', grids: [2] },
  ],
  sales: [
    { key: 'dynamics', label: 'Динамика продаж', kpis: [0, [0, 1, 2, 3]], grids: [0] },
    { key: 'clients', label: 'Скидки и клиенты', kpis: [0, [0, 1, 2, 4]], grids: [1] },
    { key: 'margin', label: 'Рост без прибыли', grids: [2] },
  ],
  deals: [
    { key: 'funnel', label: 'Воронка и потери', kpis: [0], grids: [0] },
    { key: 'managers', label: 'Результаты менеджеров', grids: [1] },
  ],
  clients: [
    { key: 'structure', label: 'Структура портфеля', kpis: [0], grids: [0] },
    { key: 'registry', label: 'Реестр клиентов', grids: [1] },
  ],
  issues: [
    { key: 'observations', label: 'Наблюдения', kpis: [0], grids: [0] },
    { key: 'tasks', label: 'Контактные задачи', grids: [1] },
  ],
  evm: [
    { key: 'cost', label: 'Освоенный объём', extras: ['panel'], kpis: [0], panels: [[0, 0], [1, 1]] },
    { key: 'efficiency', label: 'Эффективность и сроки', extras: ['panel'], kpis: [1], panels: [[0, 1], [1, 0]] },
    { key: 'packages', label: 'Реестр этапов', extras: ['panel'], grids: [2] },
  ],
  method: [
    { key: 'context', label: 'Контекст и данные', extras: ['insight'], grids: [0] },
    { key: 'scope', label: 'Границы задания', grids: [1] },
    { key: 'process', label: 'Схемы процессов', grids: [2] },
    { key: 'formulas', label: 'Формулы и перенос', grids: [3, 4] },
  ],
};

export function activeView(page, selected) {
  return views[page].find(v => v.key === selected) || views[page][0];
}

export function composeScreen(element, page, selected) {
  const view = activeView(page, selected);
  const children = [...element.children];
  const grids = children.filter(node => node.classList.contains('grid'));
  const kpis = children.filter(node => node.classList.contains('kpis'));
  const picked = [];
  for (const name of view.extras || []) {
    const node = children.find(node => node.classList.contains(name));
    if (node) picked.push(node);
  }
  if (view.kpis) {
    const [index, keep] = view.kpis;
    const node = kpis[index];
    if (node) {
      if (keep) [...node.children].forEach((child, i) => { if (!keep.includes(i)) child.remove(); });
      node.style.setProperty('--kpi-count', node.children.length);
      picked.push(node);
    }
  }
  const body = document.createElement('div');
  body.className = 'screen-body';
  if (view.panels) {
    const combined = document.createElement('div');
    combined.className = 'grid equal';
    for (const [grid, panel] of view.panels) {
      const node = grids[grid]?.children[panel];
      // Выбираем из исходных списков: удаление панели не должно сдвигать следующий индекс.
      if (node) combined.append(node.cloneNode(true));
    }
    body.append(combined);
  } else for (const index of view.grids || []) if (grids[index]) body.append(grids[index]);
  picked.push(body);
  element.replaceChildren(...picked);
  element.dataset.view = view.key;
  return view;
}
