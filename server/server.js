#!/usr/bin/env node
/*
 * Al-Husun Al-Khamsa — optional sync server.
 *
 * Accounts, cloud backup of progress, and online Halaqa (study circle) leaderboards.
 * Zero dependencies (Node.js >= 18). Data is kept in a JSON file (DATA_DIR/db.json).
 * Run behind HTTPS (e.g. Caddy or nginx); the app only talks to https:// servers.
 *
 *   PORT=8080 DATA_DIR=./data node server.js
 *
 * Privacy: the server stores only what the app uploads — progress data and the weekly commitment
 * numbers of circles the user joined. Voice recordings never leave the device. No analytics.
 */
'use strict';
const http = require('http');
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

const PORT = Number(process.env.PORT || 8080);
const DATA_DIR = process.env.DATA_DIR || path.join(__dirname, 'data');
const DB_FILE = path.join(DATA_DIR, 'db.json');
const MAX_BODY = 8 * 1024 * 1024;

fs.mkdirSync(DATA_DIR, { recursive: true });

let db = { users: {}, tokens: {}, backups: {}, circles: {} };
if (fs.existsSync(DB_FILE)) db = Object.assign(db, JSON.parse(fs.readFileSync(DB_FILE, 'utf8')));

let saveTimer = null;
function save() {
  if (saveTimer) return;
  saveTimer = setTimeout(() => {
    saveTimer = null;
    const tmp = DB_FILE + '.tmp';
    fs.writeFileSync(tmp, JSON.stringify(db));
    fs.renameSync(tmp, DB_FILE);
  }, 200);
}

function hashPassword(password, salt = crypto.randomBytes(16).toString('hex')) {
  const hash = crypto.scryptSync(password, salt, 64).toString('hex');
  return { salt, hash };
}

function newToken(username) {
  const token = crypto.randomBytes(32).toString('hex');
  db.tokens[token] = { username, createdAt: Date.now() };
  save();
  return token;
}

// Simple per-IP rate limit: 120 requests per minute, 10 auth attempts per minute.
const hits = new Map();
function limited(ip, key, max) {
  const now = Date.now();
  const k = ip + '|' + key;
  const h = hits.get(k) || { start: now, n: 0 };
  if (now - h.start > 60_000) { h.start = now; h.n = 0; }
  h.n++;
  hits.set(k, h);
  return h.n > max;
}

function send(res, code, obj) {
  const body = JSON.stringify(obj);
  res.writeHead(code, { 'Content-Type': 'application/json; charset=utf-8', 'Content-Length': Buffer.byteLength(body) });
  res.end(body);
}
const fail = (res, code, error) => send(res, code, { error });

function readBody(req) {
  return new Promise((resolve, reject) => {
    let size = 0;
    const chunks = [];
    req.on('data', (c) => {
      size += c.length;
      if (size > MAX_BODY) { reject(new Error('too large')); req.destroy(); return; }
      chunks.push(c);
    });
    req.on('end', () => {
      const text = Buffer.concat(chunks).toString('utf8');
      if (!text) return resolve({});
      try { resolve(JSON.parse(text)); } catch (e) { reject(new Error('bad json')); }
    });
    req.on('error', reject);
  });
}

function auth(req) {
  const m = /^Bearer ([0-9a-f]{64})$/.exec(req.headers['authorization'] || '');
  return m && db.tokens[m[1]] ? db.tokens[m[1]].username : null;
}

function circleCode() {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  let c;
  do { c = Array.from(crypto.randomBytes(6), (b) => chars[b % chars.length]).join(''); } while (db.circles[c]);
  return c;
}

const int = (v, min, max) => Number.isInteger(v) && v >= min && v <= max;

async function handle(req, res) {
  const ip = req.socket.remoteAddress || '';
  if (limited(ip, 'all', 120)) return fail(res, 429, 'طلبات كثيرة، حاول لاحقًا');
  const url = new URL(req.url, 'http://x');
  const p = url.pathname;
  const method = req.method;

  if (method === 'GET' && p === '/health') return send(res, 200, { ok: true });

  if (method === 'POST' && (p === '/api/register' || p === '/api/login')) {
    if (limited(ip, 'auth', 10)) return fail(res, 429, 'محاولات كثيرة، حاول بعد دقيقة');
    const b = await readBody(req);
    const username = String(b.username || '').trim();
    const password = String(b.password || '');
    if (!/^[\p{L}\p{N}_.-]{3,32}$/u.test(username)) return fail(res, 400, 'اسم المستخدم من ٣ إلى ٣٢ حرفًا أو رقمًا');
    if (password.length < 8) return fail(res, 400, 'كلمة المرور ٨ أحرف على الأقل');
    const key = username.toLowerCase();
    if (p === '/api/register') {
      if (db.users[key]) return fail(res, 409, 'اسم المستخدم مستخدم من قبل');
      db.users[key] = { username, ...hashPassword(password), createdAt: Date.now() };
      save();
      return send(res, 200, { token: newToken(key), username });
    }
    const u = db.users[key];
    if (!u) return fail(res, 401, 'اسم المستخدم أو كلمة المرور غير صحيحة');
    const { hash } = hashPassword(password, u.salt);
    if (!crypto.timingSafeEqual(Buffer.from(hash, 'hex'), Buffer.from(u.hash, 'hex'))) return fail(res, 401, 'اسم المستخدم أو كلمة المرور غير صحيحة');
    return send(res, 200, { token: newToken(key), username: u.username });
  }

  const user = auth(req);
  if (!user) return fail(res, 401, 'سجّل الدخول أولًا');

  if (p === '/api/backup') {
    if (method === 'PUT') {
      const b = await readBody(req);
      if (b.format !== 'alhusun-backup' || !Array.isArray(b.profiles)) return fail(res, 400, 'نسخة غير صالحة');
      db.backups[user] = { updatedAt: Date.now(), data: b };
      save();
      return send(res, 200, { updatedAt: db.backups[user].updatedAt });
    }
    if (method === 'GET') {
      const bk = db.backups[user];
      if (!bk) return fail(res, 404, 'لا توجد نسخة محفوظة');
      return send(res, 200, bk.data);
    }
  }

  if (method === 'POST' && p === '/api/circles') {
    const b = await readBody(req);
    const name = String(b.name || '').trim().slice(0, 60);
    if (!name) return fail(res, 400, 'اسم الحلقة مطلوب');
    const code = circleCode();
    db.circles[code] = { name, owner: user, members: [user], reports: {} };
    save();
    return send(res, 200, { code, name });
  }

  const m = /^\/api\/circles\/([A-Z0-9]{4,8})\/(join|report|leaderboard|leave)$/.exec(p);
  if (m) {
    const circle = db.circles[m[1]];
    if (!circle) return fail(res, 404, 'لا توجد حلقة بهذا الرمز');
    const action = m[2];
    if (action === 'join' && method === 'POST') {
      if (!circle.members.includes(user)) { circle.members.push(user); save(); }
      return send(res, 200, { code: m[1], name: circle.name });
    }
    if (!circle.members.includes(user)) return fail(res, 403, 'لست عضوًا في هذه الحلقة');
    if (action === 'leave' && method === 'POST') {
      circle.members = circle.members.filter((x) => x !== user);
      for (const w of Object.keys(circle.reports)) delete circle.reports[w][user];
      if (circle.members.length === 0) delete db.circles[m[1]];
      save();
      return send(res, 200, { ok: true });
    }
    if (action === 'report' && method === 'POST') {
      const b = await readBody(req);
      if (!int(b.weekStart, 0, 1e6) || !int(b.commitment, 0, 100) || !int(b.pagesMemorized, 0, 10000) ||
          !int(b.pagesReviewed, 0, 1e6) || !int(b.streak, 0, 1e5)) return fail(res, 400, 'بيانات غير صالحة');
      const displayName = String(b.displayName || user).trim().slice(0, 40);
      circle.reports[b.weekStart] = circle.reports[b.weekStart] || {};
      circle.reports[b.weekStart][user] = {
        displayName, weekStart: b.weekStart, commitment: b.commitment,
        pagesMemorized: b.pagesMemorized, pagesReviewed: b.pagesReviewed, streak: b.streak,
      };
      save();
      return send(res, 200, { ok: true });
    }
    if (action === 'leaderboard' && method === 'GET') {
      const week = Number(url.searchParams.get('week'));
      const members = Object.values(circle.reports[week] || {})
        // Commitment first (share of the week's plan completed), never speed.
        .sort((a, b) => b.commitment - a.commitment || b.streak - a.streak || a.displayName.localeCompare(b.displayName));
      return send(res, 200, { code: m[1], name: circle.name, weekStart: week, members });
    }
  }
  return fail(res, 404, 'غير موجود');
}

const server = http.createServer((req, res) => {
  handle(req, res).catch((e) => fail(res, e.message === 'too large' ? 413 : 400, 'طلب غير صالح'));
});

if (require.main === module) {
  server.listen(PORT, () => console.log(`Al-Husun sync server on :${PORT}, data in ${DATA_DIR}`));
}
module.exports = { server };
