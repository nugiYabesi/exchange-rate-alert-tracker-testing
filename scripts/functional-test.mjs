const base = 'http://localhost:8081/api';
const stamp = new Date().toISOString().replace(/[-:.TZ]/g,'').slice(0,14);
const email = `ft${stamp}@example.com`;
const email2 = `ft${stamp}.b@example.com`;
const pass = 'Password123';
let passCount = 0, failCount = 0;
const rows = [];

async function call(method, path, body, token) {
  const headers = {};
  if (token) headers['Authorization'] = 'Bearer ' + token;
  const opts = { method, headers };
  if (body !== undefined && body !== null) {
    headers['Content-Type'] = 'application/json';
    opts.body = JSON.stringify(body);
  }
  try {
    const res = await fetch(base + path, opts);
    const text = await res.text();
    return { status: res.status, text };
  } catch (e) {
    return { status: -1, text: String(e) };
  }
}

async function check(id, desc, expected, method, path, body, token) {
  const r = await call(method, path, body, token);
  const ok = expected.includes(r.status);
  if (ok) passCount++; else failCount++;
  const result = ok ? 'PASS' : 'FAIL';
  rows.push({id, desc, expected: expected.join('/'), actual: r.status, result, body: r.text.slice(0,120)});
  console.log(`${id} | ${desc} | expected ${expected.join('/')} | actual ${r.status} | ${result}`);
  return r;
}

// AUTH
await check('FT-01','Register valid user',[201],'POST','/auth/register',{name:'FT One',email,password:pass},null);
await check('FT-02','Register duplicate email',[400],'POST','/auth/register',{name:'FT One',email,password:pass},null);
await check('FT-03','Register invalid email',[400],'POST','/auth/register',{name:'Bad',email:'not-an-email',password:pass},null);
await check('FT-04','Register short password',[400],'POST','/auth/register',{name:'Short',email:`short${stamp}@example.com`,password:'short'},null);
const login = await check('FT-05','Login valid credentials',[200],'POST','/auth/login',{email,password:pass},null);
let token; try { token = JSON.parse(login.text).token; } catch {}
await check('FT-06','Login wrong password',[401],'POST','/auth/login',{email,password:'wrongPassword1'},null);
await check('FT-07','Get current user with token',[200],'GET','/auth/me',null,token);
await check('FT-08','Get current user without token',[401],'GET','/auth/me',null,null);

// CURRENCY READS
await check('FT-09','Active currencies without token',[401],'GET','/currencies/active',null,null);
await check('FT-10','Active currencies with token',[200],'GET','/currencies/active',null,token);
await check('FT-11','All currencies (public)',[200],'GET','/currencies/all',null,null);
await check('FT-12','Unused currencies (public)',[200],'GET','/currencies/unused',null,null);

// ALERTS
const expiry = new Date(Date.now()+20*864e5).toISOString().slice(0,10);
const alert = {currencyPair:'USD/RWF',targetRate:1,direction:'ABOVE',notificationChannel:'EMAIL',expiryDate:expiry};
await check('FT-13','Create valid alert',[201],'POST','/rate-alerts/save',alert,token);
await check('FT-14','Create alert unknown pair',[400],'POST','/rate-alerts/save',{currencyPair:'XXX/YYY',targetRate:1,direction:'ABOVE',notificationChannel:'EMAIL'},token);
await check('FT-15','Create alert zero target',[400],'POST','/rate-alerts/save',{currencyPair:'USD/RWF',targetRate:0,direction:'ABOVE',notificationChannel:'EMAIL'},token);
await check('FT-16','Create alert invalid direction',[400],'POST','/rate-alerts/save',{currencyPair:'USD/RWF',targetRate:1,direction:'SIDEWAYS',notificationChannel:'EMAIL'},token);
await check('FT-17','Create SMS alert without phone',[400],'POST','/rate-alerts/save',{currencyPair:'USD/RWF',targetRate:1,direction:'BELOW',notificationChannel:'SMS'},token);
await check('FT-18','Create duplicate active alert',[409],'POST','/rate-alerts/save',alert,token);

const all = await call('GET','/rate-alerts/all',null,token);
let alerts = []; try { alerts = JSON.parse(all.text); } catch {}
const mine = Array.isArray(alerts) ? alerts.find(a => a.currencyPair==='USD/RWF' && a.status==='ACTIVE') : null;
const alertId = mine ? mine.id : null;
console.log('   [resolved alertId=' + alertId + ']');
await check('FT-19','Read own alert by id',[200],'GET','/rate-alerts/'+alertId,null,token);
await check('FT-20','Update own alert rate/direction',[200],'PUT','/rate-alerts/update/'+alertId,{targetRate:2,direction:'BELOW'},token);
await check('FT-21','Pause active alert',[200],'PATCH','/rate-alerts/'+alertId+'/status?status=PAUSED',null,token);
await check('FT-22','Reactivate paused alert',[200],'PATCH','/rate-alerts/'+alertId+'/status?status=ACTIVE',null,token);
await check('FT-23','Invalid transition ACTIVE->NOTIFIED',[400],'PATCH','/rate-alerts/'+alertId+'/status?status=NOTIFIED',null,token);
await check('FT-24','Filter alerts by status',[200],'GET','/rate-alerts/by-status?status=ACTIVE',null,token);
const start = new Date().toISOString().slice(0,10), end = new Date(Date.now()+30*864e5).toISOString().slice(0,10);
await check('FT-25','Filter alerts between dates',[200],'GET',`/rate-alerts/between?start=${start}&end=${end}`,null,token);
await check('FT-26','Stats by status',[200],'GET','/rate-alerts/stats/by-status',null,token);
await check('FT-27','Paginated alerts',[200],'GET','/rate-alerts/page?page=0&size=5',null,token);
await check('FT-28','Pagination invalid page size',[400],'GET','/rate-alerts/page?page=-1&size=5',null,token);

// CROSS-USER
await call('POST','/auth/register',{name:'FT Two',email:email2,password:pass},null);
const login2 = await call('POST','/auth/login',{email:email2,password:pass},null);
let token2; try { token2 = JSON.parse(login2.text).token; } catch {}
await check('FT-29','Second user cannot read first user alert',[404],'GET','/rate-alerts/'+alertId,null,token2);
await check('FT-30','Second user cannot delete first user alert',[404],'DELETE','/rate-alerts/delete/'+alertId,null,token2);

// RATES
await check('FT-31','Latest rate for active pair',[200,204],'GET','/rates/USD/RWF/latest',null,token);
await check('FT-32','Latest rate without token',[401],'GET','/rates/USD/RWF/latest',null,null);
await check('FT-33','Latest rate for unknown pair',[404],'GET','/rates/AAA/BBB/latest',null,token);

// NOTIFICATIONS / DASHBOARD
await check('FT-34','Notification history for user',[200],'GET','/alert-notifications/mine',null,token);
await check('FT-35','Notification history without token',[401],'GET','/alert-notifications/mine',null,null);
await check('FT-36','Dashboard summary',[200],'GET','/dashboard/summary',null,token);
await check('FT-37','Dashboard summary without token',[401],'GET','/dashboard/summary',null,null);

// LOGOUT
await check('FT-38','Logout invalidates session',[204],'POST','/auth/logout',null,token);
await check('FT-39','Session unusable after logout',[401],'GET','/auth/me',null,token);

console.log(`\nTOTAL: ${passCount} passed, ${failCount} failed`);
console.log(`accounts: ${email} , ${email2}`);

// cleanup (not reported): re-login and delete both accounts
try {
  const l1 = await call('POST','/auth/login',{email,password:pass},null);
  const t1 = JSON.parse(l1.text).token;
  await call('DELETE','/auth/account',null,t1);
  const l2 = await call('POST','/auth/login',{email:email2,password:pass},null);
  const t2 = JSON.parse(l2.text).token;
  await call('DELETE','/auth/account',null,t2);
  console.log('cleanup done');
} catch(e) { console.log('cleanup skipped: '+e); }
