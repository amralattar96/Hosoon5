// End-to-end test of the sync server: node server/test.js
'use strict';
const assert = require('assert');
const os = require('os');
const path = require('path');
const fs = require('fs');
process.env.DATA_DIR = fs.mkdtempSync(path.join(os.tmpdir(), 'husun-'));
const { server } = require('./server');

async function main() {
  await new Promise((r) => server.listen(0, r));
  const base = `http://127.0.0.1:${server.address().port}`;
  const call = async (method, p, body, token) => {
    const res = await fetch(base + p, {
      method, headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
      body: body ? JSON.stringify(body) : undefined,
    });
    return { status: res.status, json: await res.json() };
  };
  const a = await call('POST', '/api/register', { username: 'ahmad', password: 'password1' });
  assert.strictEqual(a.status, 200);
  assert.strictEqual((await call('POST', '/api/register', { username: 'Ahmad', password: 'password1' })).status, 409);
  assert.strictEqual((await call('POST', '/api/login', { username: 'ahmad', password: 'wrong-pass' })).status, 401);
  const login = await call('POST', '/api/login', { username: 'ahmad', password: 'password1' });
  assert.strictEqual(login.status, 200);
  const t1 = login.json.token;
  const t2 = (await call('POST', '/api/register', { username: 'yusuf', password: 'password2' })).json.token;

  assert.strictEqual((await call('GET', '/api/backup', null, t1)).status, 404);
  const backup = { format: 'alhusun-backup', version: 1, exportedAt: 1, profiles: [{ profile: { name: 'أحمد' } }] };
  assert.strictEqual((await call('PUT', '/api/backup', backup, t1)).status, 200);
  assert.deepStrictEqual((await call('GET', '/api/backup', null, t1)).json, backup);
  assert.strictEqual((await call('GET', '/api/backup', null, t2)).status, 404);
  assert.strictEqual((await call('GET', '/api/backup')).status, 401);

  const circle = await call('POST', '/api/circles', { name: 'حلقة الفجر' }, t1);
  const code = circle.json.code;
  assert.match(code, /^[A-Z0-9]{6}$/);
  assert.strictEqual((await call('POST', `/api/circles/${code}/report`, { weekStart: 100, commitment: 50, pagesMemorized: 3, pagesReviewed: 40, streak: 2 }, t2)).status, 403);
  assert.strictEqual((await call('POST', `/api/circles/${code}/join`, {}, t2)).status, 200);
  await call('POST', `/api/circles/${code}/report`, { displayName: 'أحمد', weekStart: 100, commitment: 70, pagesMemorized: 7, pagesReviewed: 140, streak: 9 }, t1);
  await call('POST', `/api/circles/${code}/report`, { displayName: 'يوسف', weekStart: 100, commitment: 95, pagesMemorized: 3, pagesReviewed: 60, streak: 4 }, t2);
  assert.strictEqual((await call('POST', `/api/circles/${code}/report`, { weekStart: 100, commitment: 150, pagesMemorized: 1, pagesReviewed: 1, streak: 1 }, t2)).status, 400);
  const board = await call('GET', `/api/circles/${code}/leaderboard?week=100`, null, t1);
  // Ranked by commitment, not by pages memorized.
  assert.deepStrictEqual(board.json.members.map((m) => m.displayName), ['يوسف', 'أحمد']);
  assert.strictEqual((await call('POST', `/api/circles/${code}/leave`, {}, t2)).status, 200);
  assert.strictEqual((await call('GET', `/api/circles/${code}/leaderboard?week=100`, null, t1)).json.members.length, 1);
  server.close();
  console.log('server tests passed');
}
main().catch((e) => { console.error(e); process.exit(1); });
