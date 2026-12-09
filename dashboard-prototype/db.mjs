import { spawn } from 'node:child_process';
import { readFile } from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

export const root = path.dirname(fileURLToPath(import.meta.url));
let cache = null;
let pending = null;
let loadedAt = 0;

export async function readDatabase(force = false) {
  if (!force && cache && Date.now() - loadedAt < 30_000) return cache;
  if (pending) return pending;
  pending = load().then(data => {
    cache = data;
    loadedAt = Date.now();
    return data;
  }).finally(() => { pending = null; });
  return pending;
}

async function load() {
  const sql = await readFile(path.join(root, 'sql/dashboard.sql'), 'utf8');
  const text = await queryPostgres(sql);
  const data = JSON.parse(text);
  if (!data.meta || data.meta.run_status !== 'completed') throw new Error('В БД нет завершённого запуска генератора. Выполните миграции и генерацию.');
  return data;
}

export async function queryPostgres(sql) {
  const args = ['compose', '-f', path.join(root, '..', 'compose.yaml'), 'exec', '-T', 'postgres',
    'psql', '-X', '-qAt', '-v', 'ON_ERROR_STOP=1', '-U', 'stroypartner', '-d', 'stroypartner', '-f', '-'];
  return new Promise((resolve, reject) => {
    const child = spawn('docker', args, { cwd: path.join(root, '..'), windowsHide: true, stdio: ['pipe', 'pipe', 'pipe'] });
    const output = [];
    const errors = [];
    const timeout = setTimeout(() => { child.kill(); reject(new Error('PostgreSQL не ответил за 90 секунд')); }, 90_000);
    child.stdout.on('data', x => output.push(x));
    child.stderr.on('data', x => errors.push(x));
    child.on('error', error => { clearTimeout(timeout); reject(error); });
    child.on('close', code => {
      clearTimeout(timeout);
      if (code !== 0) reject(new Error(Buffer.concat(errors).toString('utf8').trim() || 'Не удалось прочитать PostgreSQL'));
      else resolve(Buffer.concat(output).toString('utf8').trim());
    });
    child.stdin.on('error', () => {});
    child.stdin.end(sql);
  });
}
