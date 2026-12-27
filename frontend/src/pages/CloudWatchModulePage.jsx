import React, { useEffect, useState, useCallback } from 'react';
import { LineChart as LineIcon, Server, AlertTriangle, Bell, ShieldAlert, History, Play, RefreshCw } from 'lucide-react';
import { StatCard, SeverityBadge, StatusBadge, LoadingSpinner, ErrorBanner, EmptyState } from '../components/Common';
import { ModuleFindingsPanel } from '../components/ModuleFindingsPanel';
import { ModuleAlertBanner, ModulePostureAndChecks } from '../components/ModulePostureAndChecks';
import { formatDateTime } from '../utils/formatters';

const API_ROOT = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/+$/, '');

async function cwFetch(path, options = {}) {
  const res = await fetch(`${API_ROOT}/v1/cloudwatch${path}`, {
    headers: { 'Content-Type': 'application/json', ...(options.headers || {}) },
    ...options,
  });
  const text = await res.text();
  let data = null;
  try { data = text ? JSON.parse(text) : null; } catch { data = null; }
  if (!res.ok) throw new Error(data?.message || `CloudWatch API failed (HTTP ${res.status})`);
  return data;
}

const TABS = ['Overview', 'Monitored Resources', 'Anomalies', 'Alerts', 'Findings', 'Monitoring Runs'];

export function CloudWatchModulePage({ showToast }) {
  const [tab, setTab] = useState('Overview');
  const [overview, setOverview] = useState(null);
  const [health, setHealth] = useState(null);
  const [resources, setResources] = useState([]);
  const [anomalies, setAnomalies] = useState([]);
  const [alerts, setAlerts] = useState([]);
  const [findings, setFindings] = useState([]);
  const [runs, setRuns] = useState([]);
  const [loading, setLoading] = useState(true);
  const [evaluating, setEvaluating] = useState(false);
  const [error, setError] = useState(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [ov, hl, resList, anom, al, fn, rn] = await Promise.all([
        cwFetch('/dashboard/overview'),
        cwFetch('/dashboard/health').catch(() => null),
        cwFetch('/resources').catch(() => []),
        cwFetch('/anomalies?page=0&size=25').catch(() => ({ items: [] })),
        cwFetch('/alerts?page=0&size=25').catch(() => ({ items: [] })),
        cwFetch('/findings?page=0&size=25').catch(() => ({ items: [] })),
        cwFetch('/monitoring/runs?page=0&size=20').catch(() => ({ items: [] })),
      ]);
      setOverview(ov);
      setHealth(hl);
      setResources(Array.isArray(resList) ? resList : resList?.items || []);
      setAnomalies(anom?.items || []);
      setAlerts(al?.items || []);
      setFindings(fn?.items || []);
      setRuns(rn?.items || []);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { load(); }, [load]);

  const handleEvaluate = async () => {
    setEvaluating(true);
    try {
      const to = new Date();
      const from = new Date(to.getTime() - 24 * 60 * 60 * 1000);
      await cwFetch('/anomalies/evaluate', {
        method: 'POST',
        body: JSON.stringify({ from: from.toISOString(), to: to.toISOString() }),
      });
      showToast('CloudWatch anomaly evaluation completed.', 'success');
      await load();
    } catch (err) {
      showToast(err.message, 'error');
    } finally {
      setEvaluating(false);
    }
  };

  if (loading && !overview) return <LoadingSpinner label="Connecting to CloudWatch Monitoring (port 8084)…" />;
  if (error) return <ErrorBanner title="CloudWatch Backend Error (Port 8084)" message={error} onRetry={load} />;

  return (
    <>
      <div className="hero-strip">
        <div>
          <h2>Amazon CloudWatch Monitoring &amp; Anomaly Detection</h2>
          <p>
            Health: <strong>{health?.status || 'UP'}</strong> · Mode: <strong>{health?.dataSource || 'SIMULATED'}</strong>
          </p>
        </div>
        <div style={{ display: 'flex', gap: 10 }}>
          <button className="btn btn-secondary" onClick={load} disabled={evaluating}><RefreshCw size={14} /> Refresh</button>
          <button className="btn btn-primary" onClick={handleEvaluate} disabled={evaluating}>
            <Play size={14} /> {evaluating ? 'Evaluating…' : 'Evaluate Anomalies (24h)'}
          </button>
        </div>
      </div>

      <ModuleAlertBanner
        openCount={overview?.openFindings ?? findings.filter((f) => f.status === 'OPEN').length}
        moduleLabel="CloudWatch"
      />

      <div className="kpi-grid">
        <StatCard label="Monitored Resources" value={overview?.monitoredResources ?? resources.length} icon={Server} accent />
        <StatCard label="Anomalies Detected" value={overview?.totalAnomalies ?? anomalies.length} icon={AlertTriangle} accent />
        <StatCard label="Open Alerts" value={overview?.openAlerts ?? alerts.filter((a) => a.status === 'OPEN').length} icon={Bell} />
        <StatCard label="Open Findings" value={overview?.openFindings ?? findings.filter((f) => f.status === 'OPEN').length} icon={ShieldAlert} />
      </div>

      <ModulePostureAndChecks
        moduleLabel="CloudWatch"
        totalResources={overview?.monitoredResources ?? resources.length}
        openFindings={overview?.openFindings ?? findings.filter((f) => f.status === 'OPEN').length}
        checks={[
          { code: 'CW-CPU-001', label: 'High CPU Utilization' },
          { code: 'CW-NET-002', label: 'High Network Activity' },
          { code: 'CW-ALM-003', label: 'Missing Monitoring Alarms' },
          { code: 'CW-ANM-004', label: 'Abnormal Metric Spikes' },
          { code: 'CW-THR-005', label: 'Repeated Threshold Breaches' },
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
            <div className="kv-box"><div className="kv-label">Log Groups</div><div className="kv-val">{overview?.logGroupCount ?? 0}</div></div>
            <div className="kv-box"><div className="kv-label">Memory Agent Resources</div><div className="kv-val">{overview?.resourcesWithMemoryAgent ?? 0}</div></div>
            <div className="kv-box"><div className="kv-label">Last Run Status</div><div className="kv-val">{overview?.lastRunStatus || '—'}</div></div>
            <div className="kv-box"><div className="kv-label">Last Sync</div><div className="kv-val">{formatDateTime(overview?.lastSyncAt)}</div></div>
          </div>
        )}

        {tab === 'Monitored Resources' && (
          resources.length === 0 ? <EmptyState icon={Server} title="No CloudWatch resources" description="No monitored resources returned." /> : (
            <div className="table-wrap">
              <table className="table">
                <thead><tr><th>Resource ID</th><th>Name</th><th>Type</th><th>Region</th><th>Status</th></tr></thead>
                <tbody>
                  {resources.map((r) => (
                    <tr key={r.id || r.resourceId}>
                      <td className="mono">{r.resourceId}</td>
                      <td style={{ fontWeight: 600 }}>{r.resourceName || r.resourceId}</td>
                      <td>{r.resourceType}</td>
                      <td>{r.region}</td>
                      <td><StatusBadge status={r.active ? 'ENABLED' : 'UNKNOWN'} /></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        )}

        {tab === 'Anomalies' && (
          anomalies.length === 0 ? <EmptyState icon={LineIcon} title="No anomalies detected" description="Click 'Evaluate Anomalies (24h)' to scan metric series." /> : (
            <div className="table-wrap">
              <table className="table">
                <thead><tr><th>Resource</th><th>Metric</th><th>Type</th><th>Severity</th><th>Detected</th></tr></thead>
                <tbody>
                  {anomalies.map((a) => (
                    <tr key={a.id}>
                      <td className="mono">{a.resourceId}</td>
                      <td style={{ fontWeight: 600 }}>{a.metricName}</td>
                      <td>{a.detectionType}</td>
                      <td><SeverityBadge severity={a.severity} /></td>
                      <td>{formatDateTime(a.detectedAt)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        )}

        {tab === 'Alerts' && (
          alerts.length === 0 ? <EmptyState icon={Bell} title="No CloudWatch alerts" description="No open alerts." /> : (
            <div className="table-wrap">
              <table className="table">
                <thead><tr><th>Title</th><th>Severity</th><th>Status</th><th>Action</th></tr></thead>
                <tbody>
                  {alerts.map((a) => (
                    <tr key={a.id}>
                      <td style={{ fontWeight: 600 }}>{a.title || a.message}</td>
                      <td><SeverityBadge severity={a.severity} /></td>
                      <td><StatusBadge status={a.status} /></td>
                      <td>
                        {a.status === 'OPEN' && (
                          <button className="btn btn-secondary btn-sm" onClick={async () => { await cwFetch(`/alerts/${a.id}/status`, { method: 'PATCH', body: JSON.stringify({ status: 'ACKNOWLEDGED' }) }); load(); }}>
                            Acknowledge
                          </button>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        )}

        {tab === 'Findings' && (
          <ModuleFindingsPanel
            moduleName="CLOUDWATCH"
            findings={findings}
            emptyTitle="No CloudWatch findings"
            emptyDescription="No findings generated."
            actionLabel="Mark Resolved"
            onMarkInProgress={async (id) => {
              await cwFetch(`/findings/${id}/status`, { method: 'PATCH', body: JSON.stringify({ status: 'IN_PROGRESS' }) });
              load();
            }}
            onVerifyOrResolve={async (id) => {
              await cwFetch(`/findings/${id}/status`, { method: 'PATCH', body: JSON.stringify({ status: 'RESOLVED' }) });
              load();
            }}
          />
        )}

        {tab === 'Monitoring Runs' && (
          runs.length === 0 ? <EmptyState icon={History} title="No monitoring runs yet" description="Trigger anomaly evaluation to record a run." /> : (
            <div className="table-wrap">
              <table className="table">
                <thead><tr><th>Run Type</th><th>Status</th><th>Source</th><th>Started</th></tr></thead>
                <tbody>
                  {runs.map((r) => (
                    <tr key={r.id}>
                      <td style={{ fontWeight: 600 }}>{r.runType}</td>
                      <td><StatusBadge status={r.status} /></td>
                      <td>{r.dataSource}</td>
                      <td>{formatDateTime(r.startedAt)}</td>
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
