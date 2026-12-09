import test from 'node:test';
import assert from 'node:assert/strict';
import { views, activeView } from '../public/layout.mjs';

test('compact views preserve every source panel and have stable unique routes', () => {
  const gridCounts = { overview: 3, transfers: 3, sales: 3, deals: 2, clients: 2, issues: 2, evm: 3, method: 5 };
  assert.equal(Object.values(views).flat().length, 22);
  for (const [page, list] of Object.entries(views)) {
    assert.equal(new Set(list.map(v => v.key)).size, list.length, page);
    assert.equal(activeView(page, 'unknown'), list[0]);
    const covered = new Set(list.flatMap(v => [...(v.grids || []), ...(v.panels || []).map(([index]) => index)]));
    assert.deepEqual([...covered].sort(), Array.from({ length: gridCounts[page] }, (_, i) => i), page);
  }
  const evmPanels = views.evm.flatMap(v => v.panels || []).map(pair => pair.join(':')).sort();
  assert.deepEqual(evmPanels, ['0:0', '0:1', '1:0', '1:1']);
});
