import http from 'node:http';
import { readFile, realpath } from 'node:fs/promises';
import path from 'node:path';
import { root, readDatabase } from './db.mjs';

const port = Number(process.env.DASHBOARD_PORT || 8787);
if (!Number.isInteger(port) || port < 1024 || port > 65535) throw new Error('Некорректный DASHBOARD_PORT');
const endpoints = new Set(['meta', 'clients', 'managers', 'products', 'transfers', 'tasks', 'deals', 'sales', 'projects', 'packages', 'evm']);
const mime = { '.html': 'text/html; charset=utf-8', '.css': 'text/css; charset=utf-8', '.js': 'text/javascript; charset=utf-8', '.mjs': 'text/javascript; charset=utf-8', '.png': 'image/png', '.md': 'text/plain; charset=utf-8', '.sql': 'text/plain; charset=utf-8' };
const server = http.createServer(async (req, res) => {
  const send = (status, body, type = 'application/json; charset=utf-8') => {
    res.writeHead(status, { 'Content-Type': type, 'Cache-Control': 'no-store', 'X-Content-Type-Options': 'nosniff', 'Content-Security-Policy': "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' blob:; connect-src 'self'; object-src 'none'; frame-ancestors 'none'" });
    res.end(body);
  };
  try {
    if (!new RegExp(`^(127\\.0\\.0\\.1|localhost)(:${port})?$`).test(req.headers.host || '')) return send(403, '{}');
    if (req.method !== 'GET') return send(405, JSON.stringify({ error: 'Разрешено только чтение (GET)' }));
    const url = new URL(req.url, `http://127.0.0.1:${port}`);
    if (url.pathname === '/api/health') return send(200, JSON.stringify({ status: 'ok', mode: 'local', database: 'stroypartner' }));
    if (url.pathname === '/api/data' || url.pathname.startsWith('/api/')) {
      const key = url.pathname.split('/')[2];
      if (key !== 'data' && !endpoints.has(key)) return send(404, JSON.stringify({ error: 'Неизвестный endpoint' }));
      const data = await readDatabase(url.searchParams.get('refresh') === '1');
      return send(200, JSON.stringify(key === 'data' ? data : data[key]));
    }
    if (url.pathname === '/favicon.ico') return send(204, '');
    let file;
    if (url.pathname === '/source.sql') file = path.join(root, 'sql/dashboard.sql');
    else if (/^\/sources\/(transfers|sales|evm|clients|deals|funnel|tasks)\.sql$/.test(url.pathname)) file = path.join(root, 'sql/fast-bi', path.basename(url.pathname));
    else if (url.pathname === '/guide.md') file = path.join(root, 'FAST_BI_MIGRATION.md');
    else if (url.pathname === '/as-is.png' || url.pathname === '/to-be.png') file = path.join(root, '..', 'docs/presentation', url.pathname.slice(1));
    else {
      const base = path.join(root, 'public');
      file = path.resolve(base, '.' + decodeURIComponent(url.pathname === '/' ? '/index.html' : url.pathname));
      if (!file.startsWith(base + path.sep)) return send(403, JSON.stringify({ error: 'Недоступный путь' }));
      if (!(await realpath(file)).startsWith((await realpath(base)) + path.sep)) return send(403, '{}');
    }
    const content = await readFile(file);
    send(200, content, mime[path.extname(file)] || 'application/octet-stream');
  } catch (error) {
    const missing = error.code === 'ENOENT';
    console.error(missing ? 'Ресурс не найден' : error.message);
    send(missing ? 404 : 503, JSON.stringify({ error: missing ? 'Ресурс не найден' : error.message }));
  }
});
server.requestTimeout = 100_000;
server.listen(port, '127.0.0.1', () => console.log(`СтройПартнёр: http://127.0.0.1:${port} — только локально, PostgreSQL, только чтение`));
server.on('error', error => { console.error(error.message); process.exitCode = 1; });
