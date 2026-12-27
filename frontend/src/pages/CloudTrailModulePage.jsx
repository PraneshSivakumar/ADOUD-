import React, { useEffect, useState, useCallback } from 'react';
import { Activity, ShieldAlert, Bell, Sliders, History, Play, RefreshCw } from 'lucide-react';
import { StatCard, SeverityBadge, StatusBadge, LoadingSpinner, ErrorBanner, EmptyState } from '../components/Common';
import { ModuleFindingsPanel } from '../components/ModuleFindingsPanel';
import { ModuleAlertBanner, ModulePostureAndChecks } from '../components/ModulePostureAndChecks';
import { formatDateTime } from '../utils/formatters';

const API_ROOT = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/+$/, '');

async function ctFetch(path, options = {}) {
  const res = await fetch(`${API_ROOT}/cloudtrail${path}`, {
    headers: { 'Content-Type': 'application/json', ...(options.headers || {}) },
    ...options,
  });
  const text = await res.text();
  let data = null;
  try { data = text ? JSON.parse(text) : null; } catch { data = null; }
  if (!res.ok || (data && data.success === false)) {
    throw new Error(data?.message || `CloudTrail API failed (HTTP ${res.status})`);
  }
  return data?.data !== undefined ? data.data : data;
}

const TABS = ['Overview', 'Events', 'Security Findings', 'Alerts', 'Detection Rules', 'Collection History'];

export function CloudTrailModulePage({ showToast }) {
  const [tab, setTab] = useState('Overview');
  const [summary, setSummary] = useState(null);
  const [status, setStatus] = useState(null);
  const [events, setEvents] = useState([]);
  const [findings, setFindings] = useState([]);
  const [alerts, setAlerts] = useState([]);
  const [rules, setRules] = useState([]);
  const [history, setHistory] = useState([]);
  const [loading, setLoading] = useState(true);
  const [collecting, setCollecting] = useState(false);
  const [error, setError] = useState(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [rep, st, ev, fn, al, ru, hi] = await Promise.all([
        ctFetch('/reports/summary'),
        ctFetch('/collection/status').catch(() => null),
        ctFetch('/events?page=0&size=25').catch(() => ({ content: [] })),
        ctFetch('/findings?page=0&size=25').catch(() => ({ content: [] })),
        ctFetch('/alerts?page=0&size=25').catch(() => ({ content: [] })),
        ctFetch('/rules').catch(() => []),
        ctFetch('/history?page=0&size=25').catch(() => ({ content: [] })),
      ]);
      setSummary(rep);
      setStatus(st);
      setEvents(ev?.content || ev?.items || []);
      setFindings(fn?.content || fn?.items || []);
      setAlerts(al?.content || al?.items || []);
      setRules(Array.isArray(ru) ? ru : []);
      setHistory(hi?.content || hi?.items || []);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { load(); }, [load]);

  const handleCollect = async () => {
    setCollecting(true);
    try {
      await ctFetch('/collection/start', { method: 'POST', body: JSON.stringify({}) });
      showToast('CloudTrail event collection completed.', 'success');
      await load();
    } catch (err) {
      showToast(err.message, 'error');
    } finally {
      setCollecting(false);
    }
  };

  if (loading && !summary) return <LoadingSpinner label="Connecting to CloudTrail Detector (port 8083)…" />;
  if (error) return <ErrorBanner title="CloudTrail Backend Error (Port 8083)" message={error} onRetry={load} />;

  return (
    <>
      <div className="hero-strip">
        <div>
          <h2>AWS CloudTrail Activity &amp; Threat Detector</h2>
          <p>
            Mode: <strong>{status?.mode || 'UNKNOWN'}</strong> · State: <strong>{status?.configurationState || 'UNKNOWN'}</strong>
          </p>
        </div>
        <div style={{ display: 'flex', gap: 10 }}>
          <button className="btn btn-secondary" onClick={load} disabled={collecting}><RefreshCw size={14} /> Refresh</button>
          <button className="btn btn-primary" onClick={handleCollect} disabled={collecting}>
            <Play size={14} /> {collecting ? 'Collecting Events…' : 'Collect CloudTrail Events'}
          </button>
        </div>
      </div>

      <ModuleAlertBanner
        openCount={summary?.findingSummary?.byStatus?.OPEN ?? findings.filter((f) => f.status === 'OPEN').length}
        moduleLabel="CloudTrail"
      />

      <div className="kpi-grid">
        <StatCard label="Events Collected" value={summary?.totalEventsCollected ?? 0} icon={Activity} accent />
        <StatCard label="Open Findings" value={summary?.findingSummary?.byStatus?.OPEN ?? 0} icon={ShieldAlert} accent />
        <StatCard label="Active Alerts" value={summary?.alertSummary?.byStatus?.OPEN ?? 0} icon={Bell} />
        <StatCard label="Failed API Events" value={summary?.failedEventsCount ?? 0} icon={Sliders} />
      </div>

      <ModulePostureAndChecks
        moduleLabel="CloudTrail"
        totalResources={summary?.totalEventsCollected ?? events.length}
        openFindings={summary?.findingSummary?.byStatus?.OPEN ?? findings.filter((f) => f.status === 'OPEN').length}
        checks={[
          { code: 'CT-LOG-001', label: 'Trail Logging Enabled' },
          { code: 'CT-CFG-002', label: 'Trail Configuration Validation' },
          { code: 'CT-MGT-003', label: 'Management Event Logging' },
          { code: 'CT-DAT-004', label: 'Data Event Logging' },
          { code: 'CT-CHG-005', label: 'Unexpected Config Changes' },
        ]}
      />

      <div className="card">
        <div className="tabs">
          {TABS.map((t) => (
            <button key={t} className={`tab-btn ${tab === t ? 'active' : ''}`} onClick={() => setTab(t)}>
              {t}
            </button>
          ))}
        </div>

        {tab === 'Overview' && (
          <div className="detail-kv">
            <div className="kv-box"><div className="kv-label">Events Analysed</div><div className="kv-val">{summary?.eventsAnalysed ?? 0}</div></div>
            <div className="kv-box"><div className="kv-label">Total Findings</div><div className="kv-val">{summary?.findingSummary?.totalFindings ?? 0}</div></div>
            <div className="kv-box"><div className="kv-label">Total Alerts</div><div className="kv-val">{summary?.alertSummary?.totalAlerts ?? 0}</div></div>
            <div className="kv-box"><div className="kv-label">Active Rules</div><div className="kv-val">{rules.filter((r) => r.enabled).length} / {rules.length}</div></div>
          </div>
        )}

        {tab === 'Events' && (
          events.length === 0 ? <EmptyState icon={Activity} title="No CloudTrail events stored yet" description="Click 'Collect CloudTrail Events' to ingest events." /> : (
            <div className="table-wrap">
              <table className="table">
                <thead><tr><th>Time</th><th>Event</th><th>Service</th><th>User</th><th>Source IP</th><th>Origin</th></tr></thead>
                <tbody>
                  {events.map((ev) => (
                    <tr key={ev.id}>
                      <td>{formatDateTime(ev.eventTime)}</td>
                      <td className="mono" style={{ fontWeight: 600 }}>{ev.eventName}</td>
                      <td>{ev.awsService || ev.eventSource}</td>
                      <td className="mono">{ev.username || '—'}</td>
                      <td className="mono">{ev.sourceIpAddress || '—'}</td>
                      <td><StatusBadge status={ev.eventOrigin} /></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        )}

        {tab === 'Security Findings' && (
          <ModuleFindingsPanel
            moduleName="CLOUDTRAIL"
            findings={findings}
            emptyTitle="No CloudTrail findings"
            emptyDescription="No suspicious CloudTrail patterns detected."
            actionLabel="Mark Resolved"
            onMarkInProgress={async (id) => {
              await ctFetch(`/findings/${id}/status`, { method: 'PATCH', body: JSON.stringify({ status: 'IN_PROGRESS' }) });
              load();
            }}
            onVerifyOrResolve={async (id) => {
              await ctFetch(`/findings/${id}/status`, { method: 'PATCH', body: JSON.stringify({ status: 'RESOLVED' }) });
              load();
            }}
          />
        )}

        {tab === 'Alerts' && (
          alerts.length === 0 ? <EmptyState icon={Bell} title="No CloudTrail alerts" description="No alerts triggered yet." /> : (
            <div className="table-wrap">
              <table className="table">
                <thead><tr><th>Title</th><th>Severity</th><th>Status</th></tr></thead>
                <tbody>
                  {alerts.map((a) => (
                    <tr key={a.id}>
                      <td style={{ fontWeight: 600 }}>{a.title || a.message}</td>
                      <td><SeverityBadge severity={a.severity} /></td>
                      <td><StatusBadge status={a.status} /></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        )}

        {tab === 'Detection Rules' && (
          <div className="table-wrap">
            <table className="table">
              <thead><tr><th>Rule ID</th><th>Rule</th><th>Severity</th><th>Status</th><th>Toggle</th></tr></thead>
              <tbody>
                {rules.map((r) => (
                  <tr key={r.ruleId}>
                    <td className="mono">{r.ruleId}</td>
                    <td><strong>{r.name || r.title}</strong><div style={{ fontSize: 12, color: 'var(--text-muted)' }}>{r.description}</div></td>
                    <td><SeverityBadge severity={r.severity} /></td>
                    <td><StatusBadge status={r.enabled ? 'ENABLED' : 'DISABLED'} /></td>
                    <td>
                      <button className="btn btn-secondary btn-sm" onClick={async () => { await ctFetch(`/rules/${r.ruleId}`, { method: 'PATCH', body: JSON.stringify({ enabled: !r.enabled }) }); load(); }}>
                        {r.enabled ? 'Disable' : 'Enable'}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {tab === 'Collection History' && (
          history.length === 0 ? <EmptyState icon={History} title="No collection runs yet" description="Run CloudTrail collection to see history." /> : (
            <div className="table-wrap">
              <table className="table">
                <thead><tr><th>Run ID</th><th>Source</th><th>Status</th><th>Events</th><th>Started</th></tr></thead>
                <tbody>
                  {history.map((h) => (
                    <tr key={h.id}>
                      <td className="mono">{h.id}</td>
                      <td>{h.source || 'CLOUDTRAIL'}</td>
                      <td><StatusBadge status={h.status} /></td>
                      <td>{h.eventsCollected ?? 0}</td>
                      <td>{formatDateTime(h.startedAt)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        )}
      </div>
    </>
  );
}
