import React, { useEffect, useState, useCallback } from 'react';
import { Server, Shield, ShieldAlert, Play, RefreshCw, History, CheckCircle2 } from 'lucide-react';
import { StatCard, SeverityBadge, StatusBadge, LoadingSpinner, ErrorBanner, EmptyState } from '../components/Common';
import { ModuleFindingsPanel } from '../components/ModuleFindingsPanel';
import { ModuleAlertBanner, ModulePostureAndChecks } from '../components/ModulePostureAndChecks';
import { formatDateTime } from '../utils/formatters';

const API_ROOT = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/+$/, '');

async function ec2Fetch(path, options = {}) {
  const res = await fetch(`${API_ROOT}/ec2${path}`, {
    headers: { 'Content-Type': 'application/json', ...(options.headers || {}) },
    ...options,
  });
  const text = await res.text();
  let data = null;
  try { data = text ? JSON.parse(text) : null; } catch { data = null; }
  if (!res.ok) throw new Error(data?.message || `EC2 API failed (HTTP ${res.status})`);
  return data;
}

const TABS = ['Overview', 'EC2 Instances', 'Security Groups', 'Security Findings', 'Scan History'];

export function Ec2ModulePage({ showToast }) {
  const [tab, setTab] = useState('Overview');
  const [dashboard, setDashboard] = useState(null);
  const [connStatus, setConnStatus] = useState(null);
  const [instances, setInstances] = useState([]);
  const [secGroups, setSecGroups] = useState([]);
  const [findings, setFindings] = useState([]);
  const [scans, setScans] = useState([]);
  const [loading, setLoading] = useState(true);
  const [scanning, setScanning] = useState(false);
  const [error, setError] = useState(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [dash, conn, inst, sg, fnd, sc] = await Promise.all([
        ec2Fetch('/dashboard'),
        ec2Fetch('/connection/status').catch(() => null),
        ec2Fetch('/instances').catch(() => []),
        ec2Fetch('/security-groups').catch(() => []),
        ec2Fetch('/findings').catch(() => []),
        ec2Fetch('/scans/history').catch(() => []),
      ]);
      setDashboard(dash);
      setConnStatus(conn);
      setInstances(Array.isArray(inst) ? inst : inst?.items || []);
      setSecGroups(Array.isArray(sg) ? sg : sg?.items || []);
      setFindings(Array.isArray(fnd) ? fnd : fnd?.items || []);
      setScans(Array.isArray(sc) ? sc : sc?.items || []);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { load(); }, [load]);

  const handleScan = async () => {
    setScanning(true);
    try {
      await ec2Fetch('/scan', { method: 'POST', body: JSON.stringify({ region: connStatus?.region || 'us-east-1', scanType: 'FULL' }) });
      showToast('EC2 security scan completed.', 'success');
      await load();
    } catch (err) {
      showToast(err.message, 'error');
    } finally {
      setScanning(false);
    }
  };

  const handleVerifyFinding = async (id) => {
    try {
      await ec2Fetch(`/findings/${id}/verify`, { method: 'POST' });
      showToast('EC2 finding verification executed.', 'success');
      await load();
    } catch (err) {
      showToast(err.message, 'error');
    }
  };

  if (loading && !dashboard) return <LoadingSpinner label="Connecting to EC2 Resource Intelligence (port 8082)…" />;
  if (error) return <ErrorBanner title="EC2 Backend Error (Port 8082)" message={error} onRetry={load} />;

  return (
    <>
      <div className="hero-strip">
        <div>
          <h2>Amazon EC2 Resource Intelligence</h2>
          <p>
            Connection: <strong>{connStatus?.connected ? `Connected (${connStatus.accountId})` : connStatus?.demoMode ? 'Demo Mode' : 'Not Connected'}</strong> · Region: <strong>{connStatus?.region || 'us-east-1'}</strong>
          </p>
        </div>
        <div style={{ display: 'flex', gap: 10 }}>
          <button className="btn btn-secondary" onClick={load} disabled={scanning}><RefreshCw size={14} /> Refresh</button>
          <button className="btn btn-primary" onClick={handleScan} disabled={scanning}>
            <Play size={14} /> {scanning ? 'Scanning EC2…' : 'Scan All EC2 Resources'}
          </button>
        </div>
      </div>

      <ModuleAlertBanner
        openCount={dashboard?.openFindings ?? findings.filter((f) => f.status === 'OPEN').length}
        moduleLabel="EC2"
      />

      <div className="kpi-grid">
        <StatCard label="Total EC2 Instances" value={dashboard?.totalInstances ?? instances.length} icon={Server} accent />
        <StatCard label="Running Instances" value={dashboard?.runningInstances ?? 0} icon={CheckCircle2} accent />
        <StatCard label="Security Groups" value={dashboard?.totalSecurityGroups ?? secGroups.length} icon={Shield} />
        <StatCard label="Open EC2 Findings" value={dashboard?.openFindings ?? findings.filter((f) => f.status === 'OPEN').length} icon={ShieldAlert} />
      </div>

      <ModulePostureAndChecks
        moduleLabel="EC2"
        totalResources={dashboard?.totalInstances ?? instances.length}
        openFindings={dashboard?.openFindings ?? findings.filter((f) => f.status === 'OPEN').length}
        checks={[
          { code: 'EC2-SG-001', label: 'Insecure Security Groups' },
          { code: 'EC2-IMDS-002', label: 'IMDSv2 Enforcement' },
          { code: 'EC2-CPU-003', label: 'High CPU Utilization' },
          { code: 'EC2-NET-004', label: 'Unusual Network Traffic' },
          { code: 'EC2-IDLE-005', label: 'Unnecessary Running Instances' },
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
            <div className="kv-box"><div className="kv-label">Critical Findings</div><div className="kv-val">{dashboard?.criticalFindings ?? 0}</div></div>
            <div className="kv-box"><div className="kv-label">High Risk Findings</div><div className="kv-val">{dashboard?.highFindings ?? 0}</div></div>
            <div className="kv-box"><div className="kv-label">Medium Risk Findings</div><div className="kv-val">{dashboard?.mediumFindings ?? 0}</div></div>
            <div className="kv-box"><div className="kv-label">Stopped / Pending</div><div className="kv-val">{(dashboard?.stoppedInstances ?? 0) + (dashboard?.pendingInstances ?? 0)}</div></div>
          </div>
        )}

        {tab === 'EC2 Instances' && (
          instances.length === 0 ? (
            <EmptyState icon={Server} title="No EC2 instances scanned yet" description="Click 'Scan All EC2 Resources' above to fetch EC2 instances." />
          ) : (
            <div className="table-wrap">
              <table className="table">
                <thead><tr><th>Instance ID</th><th>Name</th><th>Type</th><th>State</th><th>Region</th><th>Public IP</th></tr></thead>
                <tbody>
                  {instances.map((i) => (
                    <tr key={i.instanceId || i.id}>
                      <td className="mono">{i.instanceId}</td>
                      <td>{i.name || '—'}</td>
                      <td className="mono">{i.instanceType}</td>
                      <td><StatusBadge status={i.state} /></td>
                      <td>{i.region}</td>
                      <td className="mono">{i.publicIp || 'Private'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        )}

        {tab === 'Security Groups' && (
          secGroups.length === 0 ? (
            <EmptyState icon={Shield} title="No security groups found" description="Run an EC2 scan to inspect security group ingress/egress rules." />
          ) : (
            <div className="table-wrap">
              <table className="table">
                <thead><tr><th>Group ID</th><th>Name</th><th>VPC ID</th><th>Description</th></tr></thead>
                <tbody>
                  {secGroups.map((sg) => (
                    <tr key={sg.groupId || sg.id}>
                      <td className="mono">{sg.groupId}</td>
                      <td style={{ fontWeight: 600 }}>{sg.groupName}</td>
                      <td className="mono">{sg.vpcId || '—'}</td>
                      <td>{sg.description || '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        )}

        {tab === 'Security Findings' && (
          <ModuleFindingsPanel
            moduleName="EC2"
            findings={findings}
            emptyTitle="No EC2 security findings"
            emptyDescription="No open misconfigurations detected in EC2."
            actionLabel="Verify Fix"
            onMarkInProgress={async (id) => {
              await ec2Fetch(`/findings/${id}/status`, { method: 'PUT', body: JSON.stringify({ status: 'IN_PROGRESS' }) });
              load();
            }}
            onVerifyOrResolve={handleVerifyFinding}
          />
        )}

        {tab === 'Scan History' && (
          scans.length === 0 ? (
            <EmptyState icon={History} title="No EC2 scans recorded yet" description="Run an EC2 scan to record scan history." />
          ) : (
            <div className="table-wrap">
              <table className="table">
                <thead><tr><th>Scan ID</th><th>Region</th><th>Status</th><th>Started</th></tr></thead>
                <tbody>
                  {scans.map((s) => (
                    <tr key={s.id}>
                      <td className="mono">{s.scanCode || s.id}</td>
                      <td>{s.region || '—'}</td>
                      <td><StatusBadge status={s.status} /></td>
                      <td>{formatDateTime(s.startedAt || s.createdAt)}</td>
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
