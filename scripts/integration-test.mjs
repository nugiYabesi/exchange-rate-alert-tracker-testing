const api = 'http://localhost:8081/api';
const fe = 'http://localhost:5173';
const stamp = new Date().toISOString().replace(/[-:.TZ]/g,'').slice(0,14);
const email = `it${stamp}@example.com`;
const email2 = `it${stamp}.b@example.com`;
const pass = 'Password123';
const rows = [];
const sleep = ms => new Promise(r => setTimeout(r, ms));

async function call(url, method, body, token) {
  const headers = {};
  if (token) headers['Authorization'] = 'Bearer ' + token;
  const opts = { method, headers };
  if (body !== undefined && body !== null) { headers['Content-Type']='application/json'; opts.body = JSON.stringify(body); }
  try { const res = await fetch(url, opts); const text = await res.text(); return { status: res.status, text, json: safe(text) }; }
  catch (e) { return { status: -1, text: String(e), json: null }; }
}
function safe(t){ try { return t ? JSON.parse(t) : null; } catch { return null; } }
function rec(id, desc, expected, actual, ok, extra='') {
  rows.push({id,desc,expected,actual,result:ok?'PASS':'FAIL',extra});
  console.log(`${id} | ${desc} | expected ${expected} | actual ${actual} | ${ok?'PASS':'FAIL'} ${extra}`);
}

// setup
await call(`${api}/auth/register`,'POST',{name:'IT User',email,password:pass},null);
const login = await call(`${api}/auth/login`,'POST',{email,password:pass},null);
const token = login.json?.token;

// IT-01 token from auth accepted by alert controller
const all1 = await call(`${api}/rate-alerts/all`,'GET',null,token);
rec('IT-01','Login token accepted by rate-alert controller',200,all1.status,all1.status===200);

// IT-06 rate polling persisted a sample
const latest = await call(`${api}/rates/EUR/USD/latest`,'GET',null,token);
let ageMin = null;
if (latest.json?.timestamp) ageMin = ((Date.now()-Date.parse(latest.json.timestamp))/60000).toFixed(2);
rec('IT-06','Polling job persisted EUR/USD sample',200,latest.status,latest.status===200,`rate=${latest.json?.rate} ageMin=${ageMin}`);

// IT-02 create alert persists (controller-service-repository-mongo)
const expiry = new Date(Date.now()+20*864e5).toISOString().slice(0,10);
const alert = {currencyPair:'EUR/USD',targetRate:0.1,direction:'ABOVE',notificationChannel:'EMAIL',expiryDate:expiry};
const created = await call(`${api}/rate-alerts/save`,'POST',alert,token);
rec('IT-02a','Create alert returns success',201,created.status,created.status===201, created.text);
const all2 = await call(`${api}/rate-alerts/all`,'GET',null,token);
const found = Array.isArray(all2.json) ? all2.json.find(a=>a.currencyPair==='EUR/USD' && a.targetRate===0.1 && a.direction==='ABOVE') : null;
rec('IT-02b','Alert persisted and returned by repository-backed read',200,all2.status,all2.status===200 && !!found, found?`id=${found.id} status=${found.status}`:'not found');
const alertId = found?.id;

// IT-03 read by id round-trip
const byId = alertId ? await call(`${api}/rate-alerts/${alertId}`,'GET',null,token) : {status:-1,json:null};
rec('IT-03','Read created alert by id',200,byId.status,byId.status===200 && byId.json?.currencyPair==='EUR/USD', byId.json?`pair=${byId.json.currencyPair} status=${byId.json.status}`:'');

// IT-04 duplicate detection across service and repository
const dup = await call(`${api}/rate-alerts/save`,'POST',alert,token);
rec('IT-04','Duplicate active alert rejected (service+repository)',409,dup.status,dup.status===409, dup.text);

// IT-05 session + ownership query integration
await call(`${api}/auth/register`,'POST',{name:'IT Two',email:email2,password:pass},null);
const login2 = await call(`${api}/auth/login`,'POST',{email:email2,password:pass},null);
const token2 = login2.json?.token;
const cross = alertId ? await call(`${api}/rate-alerts/${alertId}`,'GET',null,token2) : {status:-1};
rec('IT-05','Second user blocked by ownership query',404,cross.status,cross.status===404);

// IT-07 polling -> evaluation -> notification pipeline
let triggered = false, notif = null, elapsed = 0;
const t0 = Date.now();
for (let i=0;i<36;i++) { // up to ~180s
  const a = alertId ? await call(`${api}/rate-alerts/${alertId}`,'GET',null,token) : {json:null};
  const n = await call(`${api}/alert-notifications/mine`,'GET',null,token);
  const list = Array.isArray(n.json) ? n.json : [];
  const match = list.find(x => x.rateAlert && x.rateAlert.id === alertId);
  if (a.json?.status === 'TRIGGERED' && match) { triggered = true; notif = match; elapsed = ((Date.now()-t0)/1000).toFixed(0); break; }
  if (match) notif = match;
  await sleep(5000);
}
rec('IT-07','Evaluation marks alert TRIGGERED and queues notification', 'TRIGGERED+notif', triggered?'TRIGGERED+notif':(notif?'notif-only':'none'), triggered, `elapsedSec=${elapsed} triggeringRate=${notif?.rateAlert?.triggeringRate}`);

// IT-08 notification dispatch records attempts
let attempts = 0, nstatus = notif?.status, sent = false;
if (notif) {
  const t1 = Date.now();
  for (let i=0;i<18;i++) { // up to ~90s
    const n = await call(`${api}/alert-notifications/mine`,'GET',null,token);
    const list = Array.isArray(n.json) ? n.json : [];
    const cur = list.find(x => x.rateAlert && x.rateAlert.id === alertId);
    if (cur) { nstatus = cur.status; attempts = (cur.attempts||[]).length; if (cur.status !== 'PENDING' || attempts > 0) { sent = attempts > 0; if (attempts>0) break; } }
    await sleep(5000);
  }
  rec('IT-08','Dispatcher records delivery attempt(s)', 'attempts>=1', `status=${nstatus} attempts=${attempts}`, attempts>=1, `elapsedSec=${((Date.now()-t1)/1000).toFixed(0)}`);
} else {
  rec('IT-08','Dispatcher records delivery attempt(s)','attempts>=1','no notification',false);
  attempts = 0;
}

// IT-09 Vite proxy reaches backend
const proxy = await call(`${fe}/api/currencies/all`,'GET',null,null);
rec('IT-09','Vite /api proxy forwards to backend',200,proxy.status,proxy.status===200);

// IT-10 JSON contract fields used by frontend
const cLogin = !!(login.json?.token && login.json?.subscriber?.id);
const cAlert = !!(byId.json?.id && byId.json?.currencyPair && byId.json?.status && 'targetRate' in (byId.json||{}) && byId.json?.direction);
const cNotif = notif ? !!(notif.id && notif.status && notif.rateAlert) : false;
rec('IT-10','API responses expose contract fields expected by UI',true, `login=${cLogin} alert=${cAlert} notif=${cNotif}`, cLogin && cAlert && cNotif);

const passN = rows.filter(r=>r.result==='PASS').length;
const failN = rows.length-passN;
console.log(`\nTOTAL: ${passN} passed, ${failN} failed`);
console.log(`accounts: ${email} , ${email2}`);

// cleanup
try {
  for (const [em,tk] of [[email,token],[email2,token2]]) {
    const l = await call(`${api}/auth/login`,'POST',{email:em,password:pass},null);
    if (l.json?.token) await call(`${api}/auth/account`,'DELETE',null,l.json.token);
  }
  console.log('cleanup done');
} catch(e){ console.log('cleanup skipped '+e); }
