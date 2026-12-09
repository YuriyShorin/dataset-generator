import { spawn } from 'node:child_process';
import { existsSync } from 'node:fs';
import { mkdir, writeFile, readFile, rm } from 'node:fs/promises';
import path from 'node:path';
import assert from 'node:assert/strict';
import { root } from '../db.mjs';
import { views } from '../public/layout.mjs';

const base = process.env.DASHBOARD_URL || 'http://127.0.0.1:8787';
const candidates = ['C:/Program Files/Google/Chrome/Application/chrome.exe', 'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe'];
const executable = candidates.find(existsSync);
if (!executable) throw new Error('Для проверки нужен установленный Chrome или Edge; автоматической установки нет.');
const output = path.join(root, '..', 'build', 'dashboard-qa');
await mkdir(output, { recursive: true });
const child = spawn(executable, ['--headless=new', '--disable-gpu', '--no-first-run', '--no-default-browser-check', '--disable-background-networking', '--remote-debugging-port=0', `--user-data-dir=${path.join(output, 'profile')}`, 'about:blank'], { windowsHide: true, stdio: ['ignore', 'ignore', 'pipe'] });
let socket;
const errors = [];
try {
  const endpoint = await new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error('Не запустился headless-браузер')), 20_000);
    child.stderr.on('data', data => {
      const match = data.toString().match(/DevTools listening on (ws:\/\/[^\s]+)/);
      if (match) { clearTimeout(timer); resolve(match[1]); }
    });
    child.on('error', reject);
  });
  socket = new WebSocket(endpoint);
  await new Promise((resolve, reject) => { socket.addEventListener('open', resolve, { once: true }); socket.addEventListener('error', reject, { once: true }); });
  let id = 0;
  const requests = new Map();
  socket.addEventListener('message', event => {
    const msg = JSON.parse(event.data);
    if (msg.method === 'Runtime.exceptionThrown') errors.push(msg.params.exceptionDetails.exception?.description || msg.params.exceptionDetails.text);
    if (msg.id && requests.has(msg.id)) {
      const pending = requests.get(msg.id); requests.delete(msg.id);
      if (msg.error) pending.reject(new Error(JSON.stringify(msg.error))); else pending.resolve(msg.result);
    }
  });
  const call = (method, params = {}, sessionId) => new Promise((resolve, reject) => {
    const n = ++id; requests.set(n, { resolve, reject }); socket.send(JSON.stringify({ id: n, method, params, ...(sessionId ? { sessionId } : {}) }));
  });
  const target = await call('Target.createTarget', { url: 'about:blank' });
  const attached = await call('Target.attachToTarget', { targetId: target.targetId, flatten: true });
  const session = attached.sessionId;
  const page = (method, params = {}) => call(method, params, session);
  await page('Page.enable'); await page('Runtime.enable');
  await page('Emulation.setDeviceMetricsOverride', { width: 1366, height: 768, deviceScaleFactor: 1, mobile: false });
  const evaluate = async expression => {
    const result = await page('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true });
    if (result.exceptionDetails) throw new Error(result.exceptionDetails.exception?.description || result.exceptionDetails.text);
    return result.result.value;
  };
  const waitFor = async (condition, timeout = 120_000) => {
    const start = Date.now();
    while (!await evaluate(condition)) {
      if (Date.now() - start > timeout) throw new Error('Не выполнено условие: ' + condition);
      await new Promise(resolve => setTimeout(resolve, 100));
    }
  };
  const screenshot = async name => {
    const metrics = await page('Page.getLayoutMetrics');
    const shot = await page('Page.captureScreenshot', { format: 'png', captureBeyondViewport: true, clip: { x: 0, y: 0, width: metrics.cssContentSize.width, height: Math.min(6000, metrics.cssContentSize.height), scale: 1 } });
    await writeFile(path.join(output, name + '.png'), Buffer.from(shot.data, 'base64'));
  };
  await page('Page.navigate', { url: base });
  await waitFor(`document.querySelector('#source-state')?.textContent.includes('БД подключена')`);
  console.log('Браузер: данные PostgreSQL загружены.');
  const summaries = [];
  const screens = [];
  for (const name of ['overview', 'transfers', 'sales', 'deals', 'clients', 'issues', 'evm', 'method']) {
    await evaluate(`document.querySelector('[data-nav="${name}"]').click()`);
    await waitFor(`document.querySelector('.nav-item.active')?.dataset.nav === '${name}'`, 5000);
    const info = await evaluate(`({page:'${name}', heading:document.querySelector('h1')?.textContent, charts:document.querySelectorAll('#page svg').length, tables:document.querySelectorAll('#page table').length, bad:document.querySelector('#page').innerHTML.includes('NaN')})`);
    assert.ok(info.heading); assert.equal(info.bad, false);
    summaries.push(info);
    for (const view of views[name]) {
      await evaluate(`document.querySelector('[data-view="${view.key}"]').click()`);
      await waitFor(`document.querySelector('#page')?.dataset.view === '${view.key}'`, 5000);
      const dimensions = await evaluate(`({page:'${name}',view:'${view.key}',height:innerHeight,scroll:document.documentElement.scrollHeight,width:innerWidth,scrollWidth:document.documentElement.scrollWidth})`);
      assert.ok(dimensions.scroll <= dimensions.height + 1, 'Страница не помещается: ' + JSON.stringify(dimensions));
      assert.ok(dimensions.scrollWidth <= dimensions.width + 1, 'Горизонтальный выход страницы: ' + JSON.stringify(dimensions));
      screens.push(dimensions);
      if ((name === 'overview' && view.key === 'main') || (name === 'evm' && view.key === 'cost') || (name === 'sales' && view.key === 'dynamics')) await screenshot(name);
    }
  }
  await page('Emulation.setDeviceMetricsOverride', { width: 1280, height: 720, deviceScaleFactor: 1, mobile: false });
  await new Promise(resolve => setTimeout(resolve, 200));
  for (const [name, list] of Object.entries(views)) {
    await evaluate(`location.hash='${name}/${list[0].key}'`);
    await waitFor(`document.querySelector('.nav-item.active')?.dataset.nav === '${name}'`, 5000);
    for (const view of list) {
      await evaluate(`document.querySelector('[data-view="${view.key}"]').click()`);
      await waitFor(`document.querySelector('#page')?.dataset.view === '${view.key}'`, 5000);
      const dimensions = await evaluate(`({page:'${name}',view:'${view.key}',height:innerHeight,scroll:document.documentElement.scrollHeight,width:innerWidth,scrollWidth:document.documentElement.scrollWidth})`);
      assert.ok(dimensions.scroll <= dimensions.height + 1, '1280×720: ' + JSON.stringify(dimensions));
      assert.ok(dimensions.scrollWidth <= dimensions.width + 1, '1280×720: ' + JSON.stringify(dimensions));
      screens.push(dimensions);
    }
  }
  await evaluate(`document.querySelector('[data-nav="transfers"]').click()`);
  await waitFor(`document.querySelector('#filter-phase') !== null`, 5000);
  await evaluate(`document.querySelector('[data-view="contact"]').click()`);
  await waitFor(`document.querySelector('#page')?.dataset.view === 'contact'`, 5000);
  await evaluate(`document.querySelector('#filter-details summary').click()`);
  await evaluate(`{ const field=document.querySelector('#filter-phase'); field.value='IMPLEMENTATION'; field.dispatchEvent(new Event('change',{bubbles:true})); }`);
  await evaluate(`{ const field=document.querySelector('#filter-process'); field.value='TO_BE'; field.dispatchEvent(new Event('change',{bubbles:true})); }`);
  const expected = await evaluate(`fetch('/api/transfers').then(r=>r.json()).then(rows=>rows.filter(t=>t.implementation_phase==='IMPLEMENTATION' && t.process_version==='TO_BE').length)`);
  const actual = await evaluate(`Number(document.querySelector('.kpi-value').textContent.replace(/\s/g,''))`);
  assert.equal(actual, expected, 'Фильтры стадии и регламента');
  await evaluate(`{ const field=document.querySelector('#filter-phase'); field.value='AS_IS'; field.dispatchEvent(new Event('change',{bubbles:true})); }`);
  assert.equal(await evaluate(`Number(document.querySelector('.kpi-value').textContent.replace(/\s/g,''))`), 0, 'Пустая выборка: до внедрения не было нового регламента');
  assert.equal(await evaluate(`document.querySelector('#page').innerHTML.includes('NaN')`), false);
  await evaluate(`document.querySelector('#reset-filters').click()`);
  await evaluate(`{ const field=document.querySelector('#filter-from'); field.value='2025-12-01'; field.dispatchEvent(new Event('change',{bubbles:true})); }`);
  assert.equal(await evaluate(`document.querySelector('#page').innerHTML.includes('NaN')`), false);
  await evaluate(`document.querySelector('#reset-filters').click()`);
  await evaluate(`document.querySelector('[data-nav="clients"]').click()`);
  await waitFor(`document.querySelector('[data-view="registry"]') !== null`, 5000);
  await evaluate(`document.querySelector('[data-view="registry"]').click()`);
  await waitFor(`document.querySelector('[data-client]') !== null`, 5000);
  await evaluate(`document.querySelector('[data-client]').click()`);
  assert.equal(await evaluate(`document.querySelector('#detail').open`), true);
  await evaluate(`document.querySelector('#close-detail').click()`);
  await evaluate(`{ const field=document.querySelector('[data-search="clients"]'); field.value='СтройАльянс'; field.dispatchEvent(new Event('input',{bubbles:true})); }`);
  await new Promise(resolve => setTimeout(resolve, 300));
  assert.equal(await evaluate(`Array.from(document.querySelectorAll('#page [data-client]')).every(el=>el.textContent.includes('СтройАльянс'))`), true, 'Поиск по клиентам');
  await evaluate(`{ const field=document.querySelector('[data-search="clients"]'); field.value=''; field.dispatchEvent(new Event('input',{bubbles:true})); }`);
  await new Promise(resolve => setTimeout(resolve, 300));
  const firstClient = await evaluate(`document.querySelector('#page [data-client]').dataset.client`);
  await evaluate(`document.querySelector('[data-page-table="clients"][data-step="1"]').click()`);
  assert.notEqual(await evaluate(`document.querySelector('#page [data-client]').dataset.client`), firstClient, 'Пагинация');
  const downloads = path.join(output, 'downloads');
  await mkdir(downloads, { recursive: true });
  const csvPath = path.join(downloads, 'clients.csv');
  await rm(csvPath, { force: true });
  await call('Browser.setDownloadBehavior', { behavior: 'allow', downloadPath: downloads });
  await evaluate(`document.querySelector('[data-export="clients"]').click()`);
  for (let n = 0; n < 50 && !existsSync(csvPath); n++) await new Promise(resolve => setTimeout(resolve, 100));
  const csv = await readFile(csvPath, 'utf8');
  assert.ok(csv.startsWith('\ufeff')); assert.ok(csv.includes('client_name')); assert.ok(csv.includes('Строй'));
  await evaluate(`document.querySelector('[data-nav="evm"]').click()`);
  await waitFor(`document.querySelector('#evm-date') !== null`, 5000);
  await evaluate(`document.querySelector('[data-view="cost"]').click()`);
  await waitFor(`document.querySelector('#page')?.dataset.view === 'cost'`, 5000);
  await evaluate(`{ const field=document.querySelector('#evm-date'); field.value='2025-05-04'; field.dispatchEvent(new Event('change',{bubbles:true})); }`);
  await screenshot('evm-planned-finish');
  await page('Emulation.setDeviceMetricsOverride', { width: 390, height: 844, deviceScaleFactor: 1, mobile: true });
  await new Promise(resolve => setTimeout(resolve, 200));
  await evaluate(`document.querySelector('[data-nav="overview"]').click()`);
  await waitFor(`document.querySelector('.nav-item.active')?.dataset.nav === 'overview'`, 5000);
  await screenshot('mobile-overview');
  const overflow = await evaluate(`({width:document.documentElement.clientWidth,scroll:document.documentElement.scrollWidth})`);
  assert.ok(overflow.scroll <= overflow.width + 1, JSON.stringify(overflow));
  assert.deepEqual(errors, [], 'Ошибки JavaScript в браузере');
  for (const suffix of ['/guide.md', '/sources/transfers.sql', '/sources/sales.sql', '/as-is.png', '/api/health']) {
    const response = await fetch(base + suffix); assert.equal(response.status, 200, suffix);
  }
  assert.equal((await fetch(base + '/api/data', { method: 'POST' })).status, 405);
  assert.equal((await fetch(base + '/api/unknown')).status, 404);
  await writeFile(path.join(output, 'result.json'), JSON.stringify({ pages: summaries, screens, phaseFilter: { expected, actual }, mobile: overflow, errors }, null, 2));
  console.log(JSON.stringify({ pages: summaries, checkedScreens: screens.length, phaseFilter: { expected, actual }, mobile: overflow, errors, screenshots: output }, null, 2));
  await call('Browser.close');
} finally {
  socket?.close(); child.kill();
}
