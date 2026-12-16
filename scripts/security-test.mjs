const api = 'http://localhost:8081/api';
const stamp = Date.now();
const user = { name: 'SecTest', email: `sec${stamp}@example.com`, password: 'Password123' };
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function call(method, path, body, token) {
  const h = {};
  if (token) h.Authorization = 'Bearer ' + token;
  const o = { method, headers: h };
  if (body) { h['Content-Type'] = 'application/json'; o.body = JSON.stringify(body); }
  const r = await fetch(api + path, o, { cache: 'no-store' });
  let t = '';
  try { t = await r.text(); } catch {}
  return { status: r.status, text: t };
}
const list = async (t) => {
  const r = await call('GET', '/alert-notifications/mine', null, t);
  try { return JSON.parse(r.text); } catch { return []; }
};

await call('POST', '/auth/register', { name: user.name, email: user.email, password: user.password }, null);
const token = JSON.parse((await call('POST', '/auth/login', { email: user.email, password: user.password }, null)).text).token;
await call('POST', '/rate-alerts/save', { currencyPair: 'EUR/USD', targetRate: 0.5, direction: 'ABOVE', notificationChannel: 'EMAIL' }, token);

let notifications = [];
const start = Date.now();
while (Date.now() - start < 130000 && notifications.length === 0) {
  await sleep(3000);
  notifications = await list(token);
}
console.log('notifications found:', JSON.stringify(notifications.map((n) => ({ id: n.id, status: n.status }))));

if (notifications.length) {
  const id = notifications[0].id;
  const control = await call('GET', '/alert-notifications/all', null, null);
  const vulnerable = await call('DELETE', `/alert-notifications/delete/${id}`, null, null);
  const after = await list(token);
  const removed = !after.some((n) => n.id === id);
  console.log(`SEC-01 control: unauth GET /all -> ${control.status} (expected 401)`);
  console.log(`SEC-01 defect: unauth DELETE /delete/{id} -> ${vulnerable.status} (expected 401)`);
  console.log(`SEC-01 notification removed without auth: ${removed} -> ${vulnerable.status === 401 ? 'PASS' : 'FAIL (DEF-01 confirmed)'}`);
}

const l2 = await call('POST', '/auth/login', { email: user.email, password: user.password }, null);
await call('DELETE', '/auth/account', null, JSON.parse(l2.text).token);
console.log('cleanup done');
