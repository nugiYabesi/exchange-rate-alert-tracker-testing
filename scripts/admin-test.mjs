const api = 'http://localhost:8081/api';
const email = process.env.ADMIN_EMAIL;
const password = process.env.ADMIN_PASSWORD;
if (!email || !password) {
  console.log('Set ADMIN_EMAIL and ADMIN_PASSWORD environment variables first.');
  process.exit(1);
}
const stamp = Date.now();
const user = { name: 'RegUser', email: `reguser${stamp}@example.com`, password: 'Password123' };
const pair = 'EUR/GBP';

async function call(method, path, body, token) {
  const h = {};
  if (token) h.Authorization = 'Bearer ' + token;
  const o = { method, headers: h };
  if (body) { h['Content-Type'] = 'application/json'; o.body = JSON.stringify(body); }
  const r = await fetch(api + path, o);
  let t = '';
  try { t = await r.text(); } catch {}
  return { status: r.status, text: t };
}

const results = [];
function rec(id, desc, exp, act, pass) {
  results.push({ id, pass });
  console.log(`${pass ? 'PASS' : 'FAIL'} | ${id} | ${desc} | expected=${exp} | actual=${act}`);
}

const login = await call('POST', '/auth/login', { email, password }, null);
if (login.status !== 200) { console.log('Admin login failed', login.status, login.text); process.exit(1); }
const at = JSON.parse(login.text).token;
const me = await call('GET', '/auth/me', null, at);
console.log('admin login', login.status, 'role', JSON.parse(me.text).role);

let all = JSON.parse((await call('GET', '/currencies/all')).text);
const existing = all.find((c) => c.name === pair);
if (existing) await call('DELETE', `/currencies/delete/${existing.id}`, null, at);

let r = await call('POST', '/currencies/save', { baseCurrency: 'EUR', quoteCurrency: 'GBP', active: true }, at);
rec('FT-40', 'Admin creates a valid new pair', 201, r.status, r.status === 201);
all = JSON.parse((await call('GET', '/currencies/all')).text);
const created = all.find((c) => c.name === pair);

r = await call('POST', '/currencies/save', { baseCurrency: 'EUR', quoteCurrency: 'GBP', active: true }, at);
rec('FT-41', 'Admin creates duplicate pair (rejected)', 400, r.status, r.status === 400);

r = await call('PATCH', `/currencies/${created.id}/deactivate`, null, at);
const active = JSON.parse((await call('GET', '/currencies/active', null, at)).text).map((c) => c.name);
all = JSON.parse((await call('GET', '/currencies/all')).text);
const after = all.find((c) => c.name === pair);
rec('FT-42', 'Admin deactivates pair', '200 & active=false', `${r.status} & active=${after?.active}`,
  r.status === 200 && after?.active === false && !active.includes(pair));

await call('POST', '/auth/register', { name: user.name, email: user.email, password: user.password }, null);
const ul = await call('POST', '/auth/login', { email: user.email, password: user.password }, null);
const ut = JSON.parse(ul.text).token;
const noTok = await call('POST', '/currencies/save', { baseCurrency: 'AUD', quoteCurrency: 'NZD', active: true }, null);
const nonAdmin = await call('POST', '/currencies/save', { baseCurrency: 'AUD', quoteCurrency: 'NZD', active: true }, ut);
const nonAdminDeact = await call('PATCH', `/currencies/${created.id}/deactivate`, null, ut);
rec('FT-43', 'Unauthenticated 401 / non-admin 403', '401/403/403',
  `${noTok.status}/${nonAdmin.status}/${nonAdminDeact.status}`,
  noTok.status === 401 && nonAdmin.status === 403 && nonAdminDeact.status === 403);

await call('DELETE', `/currencies/delete/${created.id}`, null, at);
const l2 = await call('POST', '/auth/login', { email: user.email, password: user.password }, null);
await call('DELETE', '/auth/account', null, JSON.parse(l2.text).token);
console.log(`ADMIN SUMMARY: ${results.filter((x) => x.pass).length}/${results.length} passed`);
