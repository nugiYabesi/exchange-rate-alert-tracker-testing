import React, { useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import './styles.css';

const API = '/api';

async function api(path, options = {}) {
  const token = sessionStorage.getItem('token');
  let response;
  try {
    response = await fetch(`${API}${path}`, {
      ...options,
      headers: {
        'Content-Type': 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        ...options.headers,
      },
    });
  } catch {
    if (token) {
      sessionStorage.removeItem('token');
      window.dispatchEvent(new CustomEvent('auth:expired', {
        detail: 'The backend became unavailable. Please sign in again after it restarts.',
      }));
    }
    throw new Error('The backend is unavailable. Please try again later.');
  }
  const text = await response.text();
  let data = {};
  try { data = text ? JSON.parse(text) : {}; } catch { data = { message: text }; }
  if (!response.ok) {
    if (token && (response.status === 401 || (path === '/auth/me' && response.status >= 500))) {
      sessionStorage.removeItem('token');
      window.dispatchEvent(new CustomEvent('auth:expired', {
        detail: response.status === 401
          ? 'Your session expired. Please sign in again.'
          : 'The backend became unavailable. Please sign in again after it restarts.',
      }));
    }
    const error = new Error(data.error || data.message || 'Request failed');
    error.status = response.status;
    throw error;
  }
  return data;
}

function App() {
  const [token, setToken] = useState(sessionStorage.getItem('token'));
  const [view, setView] = useState('dashboard');
  const [alerts, setAlerts] = useState([]);
  const [currencies, setCurrencies] = useState([]);
  const [allCurrencies, setAllCurrencies] = useState([]);
  const [notifications, setNotifications] = useState([]);
  const [profile, setProfile] = useState(null);
  const [loading, setLoading] = useState(Boolean(sessionStorage.getItem('token')));
  const [error, setError] = useState('');
  const [sessionNotice, setSessionNotice] = useState('');

  useEffect(() => {
    function handleSessionExpired(event) {
      setSessionNotice(event.detail);
      setToken(null);
    }
    window.addEventListener('auth:expired', handleSessionExpired);
    return () => window.removeEventListener('auth:expired', handleSessionExpired);
  }, []);

  useEffect(() => {
    if (token) {
      loadData();
    }
  }, [token]);

  useEffect(() => {
    if (!token) return undefined;
    const intervalId = window.setInterval(() => {
      api('/auth/me').catch((error) => setError(error.message));
    }, 10000);
    return () => window.clearInterval(intervalId);
  }, [token]);

  async function loadData() {
    setLoading(true);
    setError('');
    try {
      const [me, allAlerts, activeCurrencies, currencyList] = await Promise.all([
        api('/auth/me'),
        api('/rate-alerts/all'),
        api('/currencies/active'),
        api('/currencies/all'),
      ]);
      const myNotifications = await api('/alert-notifications/mine');
      setProfile(me);
      setAlerts(allAlerts);
      setNotifications(myNotifications);
      setCurrencies(activeCurrencies);
      setAllCurrencies(currencyList);
    } catch (err) {
      setError(err.message);
      if (err.status === 401) {
        sessionStorage.removeItem('token');
        setToken(null);
      }
    } finally {
      setLoading(false);
    }
  }

  async function logout() {
    await api('/auth/logout', { method: 'POST' }).catch(() => {});
    sessionStorage.removeItem('token');
    setToken(null);
  }

  if (!token) return <Auth
    notice={sessionNotice || error}
    onAuth={(newToken) => {
      setSessionNotice('');
      setError('');
      sessionStorage.setItem('token', newToken);
      setToken(newToken);
    }}
  />;

  return (
    <div className="app-shell">
      <aside>
        <h2>Exchange<span>Tracker</span></h2>
        <nav>
          <button className={view === 'dashboard' ? 'active' : ''} onClick={() => setView('dashboard')}>Dashboard</button>
          <button className={view === 'alerts' ? 'active' : ''} onClick={() => setView('alerts')}>My Alerts</button>
          <button className={view === 'history' ? 'active' : ''} onClick={() => setView('history')}>Notifications</button>
          <button className={view === 'rates' ? 'active' : ''} onClick={() => setView('rates')}>Rates</button>
          <button className={view === 'profile' ? 'active' : ''} onClick={() => setView('profile')}>Profile</button>
          {profile?.role?.toUpperCase() === 'ADMIN' && (
            <button className={view === 'currencies' ? 'active' : ''} onClick={() => setView('currencies')}>Currency Pairs</button>
          )}
        </nav>
      </aside>
      <main>
        <header>
          <div>
            <p className="eyebrow">Exchange Rate Alert Tracker</p>
            <h1>{view === 'dashboard' ? 'Dashboard' : view === 'alerts' ? 'My Alerts' : view === 'history' ? 'Notification History' : view === 'rates' ? 'Exchange Rates' : view === 'currencies' ? 'Currency Pair Management' : 'Profile'}</h1>
          </div>
          <div className="header-actions">
            {profile?.role?.toUpperCase() === 'ADMIN' && <span className="role-badge">Admin</span>}
            <button className="logout" onClick={logout}>Log out</button>
          </div>
        </header>
        {error && <div className="error">{error}</div>}
        {loading ? <p className="empty">Loading...</p> : (
          <>
            {view === 'dashboard' && <Dashboard alerts={alerts} notifications={notifications} onCreate={() => setView('alerts')} />}
            {view === 'alerts' && <Alerts alerts={alerts} currencies={currencies} profile={profile} onRefresh={loadData} />}
            {view === 'history' && <History notifications={notifications} />}
            {view === 'rates' && <Rates currencies={currencies} alerts={alerts} />}
            {view === 'profile' && <Profile profile={profile} onRefresh={loadData} onDelete={logout} />}
            {view === 'currencies' && profile?.role?.toUpperCase() === 'ADMIN' && (
              <CurrencyAdmin currencies={allCurrencies} onRefresh={loadData} />
            )}
          </>
        )}
      </main>
    </div>
  );
}

function Rates({ currencies, alerts }) {
  const activePairs = [...new Set(alerts.filter((alert) => alert.status === 'ACTIVE').map((alert) => alert.currencyPair))];
  const [pair, setPair] = useState(activePairs[0] || currencies[0]?.name || '');
  const [latest, setLatest] = useState(null);
  const [history, setHistory] = useState([]);
  const [message, setMessage] = useState('');
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (activePairs.length && !activePairs.includes(pair)) setPair(activePairs[0]);
    else if (!pair && currencies.length) setPair(currencies[0].name);
  }, [activePairs.join('|'), currencies, pair]);

  useEffect(() => {
    if (!pair) return undefined;
    let cancelled = false;
    async function loadRates() {
      const [base, quote] = pair.split('/');
      setBusy(true);
      setMessage('');
      try {
        const [current, past] = await Promise.all([
          api(`/rates/${base}/${quote}/latest`),
          api(`/rates/${base}/${quote}/history`),
        ]);
        if (!cancelled) {
          setLatest(current?.rate ? current : null);
          setHistory(past);
          if (!current?.rate) setMessage('No rate has been stored for this pair yet.');
        }
      } catch (err) {
        if (!cancelled) setMessage(err.message);
      } finally {
        if (!cancelled) setBusy(false);
      }
    }
    loadRates();
    return () => { cancelled = true; };
  }, [pair]);

  return <section className="panel">
    <div className="panel-head"><h2>Rate and recent history</h2></div>
    <label className="rate-pair-select">Currency pair
      <select value={pair} onChange={(event) => setPair(event.target.value)}>
        {currencies.map((currency) => <option key={currency.id} value={currency.name}>{currency.name}</option>)}
      </select>
    </label>
    {busy && <p>Loading rates...</p>}
    {message && <p className="empty">{message}</p>}
    {latest && <div className="rate-current"><strong>{latest.baseCurrency}/{latest.quoteCurrency}</strong><span>{latest.rate}</span><small>Updated {new Date(latest.timestamp).toLocaleString()}</small></div>}
    {history.length > 0 && <div className="table-wrap"><table><thead><tr><th>Rate</th><th>Timestamp</th></tr></thead><tbody>
      {history.map((item) => <tr key={item.id}><td>{item.rate}</td><td>{new Date(item.timestamp).toLocaleString()}</td></tr>)}
    </tbody></table></div>}
  </section>;
}

function Auth({ onAuth, notice: sessionNotice }) {
  const [stage, setStage] = useState('signin');
  const [form, setForm] = useState({
    name: '', email: '', password: '', code: '', resetToken: '', newPassword: '', confirmPassword: '',
  });
  const [showPassword, setShowPassword] = useState(false);
  const [showNewPassword, setShowNewPassword] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  function clearForm() {
    setForm({ name: '', email: '', password: '', code: '', resetToken: '', newPassword: '', confirmPassword: '' });
    setShowPassword(false);
    setShowNewPassword(false);
    setError('');
    setNotice('');
  }

  function switchAccountStage(nextStage) {
    clearForm();
    setStage(nextStage);
  }

  async function submit(event) {
    event.preventDefault();
    setError('');
    setNotice('');
    try {
      if (stage === 'signin' || stage === 'register') {
        const path = stage === 'register' ? '/auth/register' : '/auth/login';
        const data = await api(path, {
          method: 'POST',
          body: JSON.stringify({ name: form.name, email: form.email, password: form.password }),
        });
        if (stage === 'register') {
          clearForm();
          setStage('signin');
          setNotice('Account created. You can now sign in.');
        } else {
          onAuth(data.token);
        }
      } else if (stage === 'forgot') {
        const data = await api('/auth/password/forgot', {
          method: 'POST',
          body: JSON.stringify({ email: form.email }),
        });
        setStage('verify');
        setNotice(data.message);
      } else if (stage === 'verify') {
        const data = await api('/auth/password/verify', {
          method: 'POST',
          body: JSON.stringify({ email: form.email, code: form.code }),
        });
        setForm({ ...form, resetToken: data.resetToken, newPassword: '', confirmPassword: '' });
        setStage('reset');
        setNotice('');
      } else if (stage === 'reset') {
        if (form.newPassword !== form.confirmPassword) {
          setError('The passwords do not match.');
          return;
        }
        const data = await api('/auth/password/reset', {
          method: 'POST',
          body: JSON.stringify({ resetToken: form.resetToken, newPassword: form.newPassword }),
        });
        setStage('success');
        setForm({ ...form, password: '', code: '', resetToken: '', newPassword: '', confirmPassword: '' });
        setNotice(data.message);
      }
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <div className="auth-page">
      <form className="auth-card" onSubmit={submit}>
        <h1>Exchange<span>Tracker</span></h1>
        <p>{stage === 'signin' ? 'Welcome back' : stage === 'register' ? 'Create your account' : stage === 'forgot' ? 'Reset your password' : stage === 'verify' ? 'Enter your email code' : stage === 'reset' ? 'Create a new password' : 'Password updated'}</p>
        {sessionNotice && <div className="error">{sessionNotice}</div>}
        {notice && <div className="success-message">{notice}</div>}
        {(stage === 'signin' || stage === 'register' || stage === 'forgot') && (
          <>
            {stage === 'register' && <label>Name<input required value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} /></label>}
            <label>Email<input type="email" required value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} /></label>
          </>
        )}
        {stage === 'verify' && <label>Email<input type="email" value={form.email} readOnly /></label>}
        {stage === 'verify' && <label>6-digit OTP<input inputMode="numeric" autoComplete="one-time-code" pattern="[0-9]{6}" maxLength={6} required value={form.code} onChange={(e) => setForm({ ...form, code: e.target.value })} /></label>}
        {(stage === 'signin' || stage === 'register') && (
          <label>Password
            <span className="password-field">
              <input type={showPassword ? 'text' : 'password'} required minLength={stage === 'register' ? 8 : undefined} value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} />
              <button type="button" className="password-toggle" aria-label={showPassword ? 'Hide password' : 'Show password'} onClick={() => setShowPassword(!showPassword)}>{showPassword ? 'Hide' : 'Show'}</button>
            </span>
          </label>
        )}
        {stage === 'reset' && (
          <>
            <label>New password
              <span className="password-field">
                <input type={showNewPassword ? 'text' : 'password'} minLength={8} required value={form.newPassword} onChange={(e) => setForm({ ...form, newPassword: e.target.value })} />
                <button type="button" className="password-toggle" aria-label={showNewPassword ? 'Hide password' : 'Show password'} onClick={() => setShowNewPassword(!showNewPassword)}>{showNewPassword ? 'Hide' : 'Show'}</button>
              </span>
            </label>
            <label>Confirm new password<input type={showNewPassword ? 'text' : 'password'} minLength={8} required value={form.confirmPassword} onChange={(e) => setForm({ ...form, confirmPassword: e.target.value })} /></label>
          </>
        )}
        {error && <div className="error">{error}</div>}
        {stage !== 'success' && <button type="submit">{stage === 'signin' ? 'Sign in' : stage === 'register' ? 'Create account' : stage === 'forgot' ? 'Send OTP' : stage === 'verify' ? 'Verify OTP' : 'Update password'}</button>}
        {stage === 'signin' && <button type="button" className="link" onClick={() => { setForm({ ...form, password: '' }); setError(''); setNotice(''); setStage('forgot'); }}>Forgot password?</button>}
        {stage === 'signin' && <button type="button" className="link" onClick={() => switchAccountStage('register')}>New here? Create an account</button>}
        {stage === 'register' && <button type="button" className="link" onClick={() => switchAccountStage('signin')}>Already have an account? Sign in</button>}
        {(stage === 'forgot' || stage === 'verify' || stage === 'reset') && <button type="button" className="link" onClick={() => switchAccountStage('signin')}>Back to sign in</button>}
        {stage === 'success' && <button type="button" onClick={() => switchAccountStage('signin')}>Return to sign in</button>}
      </form>
    </div>
  );
}

function Dashboard({ alerts, notifications, onCreate }) {
  const active = alerts.filter((a) => a.status === 'ACTIVE');
  const triggered = alerts.filter((a) => a.status === 'TRIGGERED');
  const dashboardAlerts = [...active, ...triggered];
  const pairKey = [...new Set(dashboardAlerts.map((alert) => alert.currencyPair).filter(Boolean))].sort().join(',');
  const [latestRates, setLatestRates] = useState({});
  const [ratesLoading, setRatesLoading] = useState(false);
  const recentNotifications = [...notifications]
    .sort((a, b) => new Date(b.timestamp || b.sentDate || 0) - new Date(a.timestamp || a.sentDate || 0))
    .slice(0, 5);

  useEffect(() => {
    if (!pairKey) {
      setLatestRates({});
      setRatesLoading(false);
      return undefined;
    }
    let cancelled = false;
    const pairs = pairKey.split(',');
    setRatesLoading(true);
    Promise.all(pairs.map(async (pair) => {
      const [base, quote] = pair.split('/');
      try {
        const rate = await api(`/rates/${base}/${quote}/latest`);
        return [pair, rate?.rate ? rate : null];
      } catch {
        return [pair, null];
      }
    })).then((entries) => {
      if (!cancelled) setLatestRates(Object.fromEntries(entries));
    }).finally(() => {
      if (!cancelled) setRatesLoading(false);
    });
    return () => { cancelled = true; };
  }, [pairKey]);

  return (
    <>
      <div className="stats">
        <Stat label="Active alerts" value={active.length} />
        <Stat label="Triggered alerts" value={triggered.length} />
        <Stat label="Notifications" value={notifications.length} />
      </div>
      <section className="panel">
        <div className="panel-head"><h2>Active and triggered alerts</h2><button onClick={onCreate}>Create alert</button></div>
        {dashboardAlerts.length ? <div className="table-wrap"><AlertTable alerts={dashboardAlerts} /></div>
          : <p className="empty">You have no active or triggered alerts yet. Create your first alert.</p>}
      </section>
      <section className="panel dashboard-panel">
        <div className="panel-head"><h2>Latest tracked rates</h2></div>
        {ratesLoading && <p className="empty">Loading latest rates...</p>}
        {!ratesLoading && !pairKey && <p className="empty">Create an active alert to see its latest rate here.</p>}
        {pairKey && <div className="table-wrap"><table>
          <thead><tr><th>Pair</th><th>Latest rate</th><th>Updated</th></tr></thead>
          <tbody>{pairKey.split(',').map((pair) => {
            const latest = latestRates[pair];
            return <tr key={pair}>
              <td>{pair}</td>
              <td>{latest ? latest.rate : 'No stored rate yet'}</td>
              <td>{latest?.timestamp ? new Date(latest.timestamp).toLocaleString() : '—'}</td>
            </tr>;
          })}</tbody>
        </table></div>}
      </section>
      <section className="panel dashboard-panel">
        <div className="panel-head"><h2>Recent notifications</h2></div>
        {recentNotifications.length ? <div className="table-wrap"><table>
          <thead><tr><th>Pair</th><th>Channel</th><th>Status</th><th>Time</th></tr></thead>
          <tbody>{recentNotifications.map((item) => <tr key={item.id}>
            <td>{item.rateAlert?.currencyPair || 'Alert'}</td>
            <td>{item.channel}</td>
            <td><span className={`status ${item.status?.toLowerCase()}`}>{item.status}</span></td>
            <td>{item.timestamp ? new Date(item.timestamp).toLocaleString() : item.sentDate || '—'}</td>
          </tr>)}</tbody>
        </table></div> : <p className="empty">You have no notifications yet.</p>}
      </section>
    </>
  );
}

function Stat({ label, value }) {
  return <div className="stat"><strong>{value}</strong><span>{label}</span></div>;
}

function Alerts({ alerts, currencies, profile, onRefresh }) {
  const [showForm, setShowForm] = useState(false);
  const [form, setForm] = useState({ currencyPair: '', targetRate: '', direction: 'ABOVE', notificationChannel: 'EMAIL' });
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [editingAlert, setEditingAlert] = useState(null);
  const [editForm, setEditForm] = useState({ targetRate: '', direction: 'ABOVE' });
  const [error, setError] = useState('');
  const visibleAlerts = statusFilter === 'ALL'
    ? alerts
    : alerts.filter((alert) => alert.status === statusFilter);

  useEffect(() => {
    if (currencies.length > 0 && !currencies.some((currency) => currency.name === form.currencyPair)) {
      setForm((current) => ({ ...current, currencyPair: currencies[0].name }));
    }
  }, [currencies, form.currencyPair]);

  async function create(event) {
    event.preventDefault();
    setError('');
    if (form.notificationChannel === 'SMS' && !profile?.phoneNumber) {
      setError('A phone number is required to use SMS notifications');
      return;
    }
    try {
      await api('/rate-alerts/save', { method: 'POST', body: JSON.stringify({
        currencyPair: form.currencyPair,
        targetRate: Number(form.targetRate),
        direction: form.direction,
        notificationChannel: form.notificationChannel,
      }) });
      setShowForm(false);
      setForm({ currencyPair: currencies[0]?.name || '', targetRate: '', direction: 'ABOVE', notificationChannel: 'EMAIL' });
      await onRefresh();
    } catch (err) { setError(err.message); }
  }

  async function changeStatus(alert, status) {
    setError('');
    try {
      await api(`/rate-alerts/${alert.id}/status?status=${status}`, { method: 'PATCH' });
      await onRefresh();
    } catch (err) { setError(err.message); }
  }

  async function remove(alert) {
    if (window.confirm('Delete this alert?')) {
      setError('');
      try {
        await api(`/rate-alerts/delete/${alert.id}`, { method: 'DELETE' });
        await onRefresh();
      } catch (err) { setError(err.message); }
    }
  }

  function beginEdit(alert) {
    setEditingAlert(alert);
    setEditForm({ targetRate: String(alert.targetRate), direction: alert.direction });
    setError('');
  }

  async function saveEdit(event) {
    event.preventDefault();
    if (!editingAlert) return;
    setError('');
    try {
      await api(`/rate-alerts/update/${editingAlert.id}`, {
        method: 'PUT',
        body: JSON.stringify({
          targetRate: Number(editForm.targetRate),
          direction: editForm.direction,
        }),
      });
      setEditingAlert(null);
      await onRefresh();
    } catch (err) { setError(err.message); }
  }

  return (
    <section className="panel">
      <div className="panel-head"><h2>Alerts</h2><button onClick={() => setShowForm(!showForm)}>{showForm ? 'Cancel' : 'Create alert'}</button></div>
      {showForm && <form className="alert-form" onSubmit={create}>
        <label>Currency pair
          <select value={form.currencyPair} onChange={(e) => setForm({ ...form, currencyPair: e.target.value })} required disabled={!currencies.length}>
            {currencies.length === 0
              ? <option value="">No active pairs available</option>
              : currencies.map((currency) => <option key={currency.id} value={currency.name}>{currency.name}</option>)}
          </select>
        </label>
        <label>Target rate<input type="number" min="0.0000001" step="any" value={form.targetRate} onChange={(e) => setForm({ ...form, targetRate: e.target.value })} required /></label>
        <label>Direction<select value={form.direction} onChange={(e) => setForm({ ...form, direction: e.target.value })}><option>ABOVE</option><option>BELOW</option></select></label>
        <label>Channel<select value={form.notificationChannel} onChange={(e) => setForm({ ...form, notificationChannel: e.target.value })}><option>EMAIL</option><option>SMS</option></select></label>
        {error && <div className="error">{error}</div>}
        <button type="submit" disabled={!currencies.length}>Save alert</button>
      </form>}
      {editingAlert && <form className="alert-form edit-form" onSubmit={saveEdit}>
        <label>Target rate<input type="number" min="0.0000001" step="any" value={editForm.targetRate} onChange={(e) => setEditForm({ ...editForm, targetRate: e.target.value })} required /></label>
        <label>Direction<select value={editForm.direction} onChange={(e) => setEditForm({ ...editForm, direction: e.target.value })}><option>ABOVE</option><option>BELOW</option></select></label>
        <button type="submit">Save changes</button>
        <button type="button" className="secondary" onClick={() => setEditingAlert(null)}>Cancel</button>
      </form>}
      {error && !showForm && <div className="error">{error}</div>}
      <label className="status-filter">Filter by status
        <select value={statusFilter} onChange={(event) => setStatusFilter(event.target.value)}>
          <option value="ALL">All statuses</option>
          <option value="ACTIVE">Active</option>
          <option value="PAUSED">Paused</option>
          <option value="TRIGGERED">Triggered</option>
        </select>
      </label>
      {visibleAlerts.length ? <div className="table-wrap"><AlertTable alerts={visibleAlerts} actions={{ changeStatus, remove, edit: beginEdit }} /></div> : <p className="empty">{alerts.length ? 'No alerts match this status.' : 'You have no alerts yet.'}</p>}
    </section>
  );
}

function CurrencyAdmin({ currencies, onRefresh }) {
  const [baseCurrency, setBaseCurrency] = useState('');
  const [quoteCurrency, setQuoteCurrency] = useState('');
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');

  async function addPair(event) {
    event.preventDefault();
    setError('');
    setMessage('');
    try {
      const result = await api('/currencies/save', {
        method: 'POST',
        body: JSON.stringify({ baseCurrency, quoteCurrency }),
      });
      setMessage(result.message || 'Currency pair added.');
      setBaseCurrency('');
      setQuoteCurrency('');
      await onRefresh();
    } catch (err) {
      setError(err.message);
    }
  }

  async function deactivate(currency) {
    if (!window.confirm(`Deactivate ${currency.name}? It will no longer be available for new alerts.`)) {
      return;
    }
    setError('');
    setMessage('');
    try {
      const result = await api(`/currencies/${currency.id}/deactivate`, { method: 'PATCH' });
      setMessage(result.message || `${currency.name} deactivated.`);
      await onRefresh();
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <>
      <section className="panel">
        <div className="panel-head"><h2>Add currency pair</h2></div>
        <form className="currency-form" onSubmit={addPair}>
          <label>Base currency code
            <input required minLength={3} maxLength={3} pattern="[A-Za-z]{3}" value={baseCurrency}
              onChange={(event) => setBaseCurrency(event.target.value.toUpperCase())} placeholder="USD" />
          </label>
          <label>Quote currency code
            <input required minLength={3} maxLength={3} pattern="[A-Za-z]{3}" value={quoteCurrency}
              onChange={(event) => setQuoteCurrency(event.target.value.toUpperCase())} placeholder="RWF" />
          </label>
          <button type="submit">Add pair</button>
        </form>
        {error && <div className="error">{error}</div>}
        {message && <p className="saved">{message}</p>}
      </section>
      <section className="panel currency-list">
        <div className="panel-head"><h2>Supported pairs</h2></div>
        {currencies.length ? <div className="table-wrap">
          <table>
            <thead><tr><th>Pair</th><th>Status</th><th>Action</th></tr></thead>
            <tbody>{currencies.map((currency) => <tr key={currency.id}>
              <td>{currency.name}</td>
              <td><span className={`status ${currency.active ? 'active' : 'inactive'}`}>{currency.active ? 'Active' : 'Inactive'}</span></td>
              <td>{currency.active
                ? <button className="danger" onClick={() => deactivate(currency)}>Deactivate</button>
                : '—'}</td>
            </tr>)}</tbody>
          </table>
        </div> : <p className="empty">No currency pairs are configured.</p>}
      </section>
    </>
  );
}

function AlertTable({ alerts, actions }) {
  return <table><thead><tr><th>Pair</th><th>Target</th><th>Direction</th><th>Channel</th><th>Status</th>{actions && <th>Actions</th>}</tr></thead>
    <tbody>{alerts.map((alert) => <tr key={alert.id}>
      <td>{alert.currencyPair}</td><td>{alert.targetRate}</td><td>{alert.direction}</td><td>{alert.notificationChannel}</td>
      <td><span className={`status ${alert.status?.toLowerCase()}`}>{alert.status}</span></td>
      {actions && <td className="actions">
       {alert.status === 'ACTIVE' && actions.edit && <button onClick={() => actions.edit(alert)}>Edit</button>}
        {alert.status === 'ACTIVE' && <button onClick={() => actions.changeStatus(alert, 'PAUSED')}>Pause</button>}
        {alert.status === 'PAUSED' && <button onClick={() => actions.changeStatus(alert, 'ACTIVE')}>Resume</button>}
        <button className="danger" onClick={() => actions.remove(alert)}>Delete</button>
      </td>}
    </tr>)}</tbody></table>;
}

function History({ notifications }) {
  return (
    <section className="panel">
      <div className="panel-head"><h2>Notification history</h2></div>
      {notifications.length ? <div className="table-wrap"><table>
        <thead><tr><th>Alert</th><th>Channel</th><th>Status</th><th>Attempts</th><th>Time</th></tr></thead>
        <tbody>{notifications.map((item) => <tr key={item.id}>
          <td>{item.rateAlert?.currencyPair || 'Alert'}</td>
          <td>{item.channel}</td>
          <td><span className={`status ${item.status?.toLowerCase()}`}>{item.status}</span></td>
          <td>{item.attempts?.length || 0}</td>
          <td>{item.timestamp ? new Date(item.timestamp).toLocaleString() : item.sentDate}</td>
        </tr>)}</tbody>
      </table></div> : <p className="empty">No notification attempts yet.</p>}
    </section>
  );
}

function Profile({ profile, onRefresh, onDelete }) {
  const [form, setForm] = useState({
    name: profile?.firstName || '',
    notificationEmail: profile?.notificationEmail || profile?.email || '',
    phoneNumber: profile?.phoneNumber || '',
  });
  const [message, setMessage] = useState('');

  async function save(event) {
    event.preventDefault();
    try {
      await api('/auth/profile', { method: 'PUT', body: JSON.stringify(form) });
      setMessage('Profile updated');
      onRefresh();
    } catch (err) {
      setMessage(err.message);
    }
  }

  async function removeAccount() {
    if (window.confirm('Delete your account and all its alerts?')) {
      await api('/auth/account', { method: 'DELETE' });
      sessionStorage.removeItem('token');
      onDelete();
    }
  }

  return (
    <section className="panel profile">
      <div className="panel-head"><h2>Profile details</h2></div>
      <form onSubmit={save}>
        <label>Name<input value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} /></label>
        <label>Notification email<input type="email" value={form.notificationEmail} onChange={(e) => setForm({ ...form, notificationEmail: e.target.value })} /></label>
        <label>Phone number<input value={form.phoneNumber} onChange={(e) => setForm({ ...form, phoneNumber: e.target.value })} /></label>
        {message && <p className="saved">{message}</p>}
        <button type="submit">Save changes</button>
      </form>
      <button className="danger delete-account" onClick={removeAccount}>Delete account</button>
    </section>
  );
}

createRoot(document.getElementById('root')).render(<App />);
