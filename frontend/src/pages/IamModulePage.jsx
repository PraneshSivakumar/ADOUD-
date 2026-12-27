import React, { useEffect, useState, useCallback } from 'react';
import { KeyRound, Users, ShieldAlert, Play, RefreshCw, History, FileCheck2 } from 'lucide-react';
import { StatCard, SeverityBadge, StatusBadge, LoadingSpinner, ErrorBanner, EmptyState } from '../components/Common';
import { ModuleFindingsPanel } from '../components/ModuleFindingsPanel';
import { ModuleAlertBanner, ModulePostureAndChecks } from '../components/ModulePostureAndChecks';
import { formatDateTime } from '../utils/formatters';

const API_ROOT = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/+$/, '');

async function iamFetch(path, options = {}) {
  const res = await fetch(`${API_ROOT}/iam${path}`, {
    headers: { 'Content-Type': 'application/json', ...(options.headers || {}) },
    ...options,
  });
  const text = await res.text();
  let data = null;
  try { data = text ? JSON.parse(text) : null; } catch { data = null; }
  if (!res.ok) throw new Error(data?.message || `IAM API failed (HTTP ${res.status})`);
  return data?.data !== undefined ? data.data : data;
}

const TABS = ['Overview', 'Users', 'Groups', 'Roles', 'Policies', 'Security Findings', 'Scan History'];

export function IamModulePage({ showToast }) {
  const [tab, setTab] = useState('Overview');
  const [overview, setOverview] = useState(null);
  const [users, setUsers] = useState([]);
  const [groups, setGroups] = useState([]);
  const [roles, setRoles] = useState([]);
  const [policies, setPolicies] = useState([]);
  const [findings, setFindings] = useState([]);
  const [scans, setScans] = useState([]);
  const [loading, setLoading] = useState(true);
  const [scanning, setScanning] = useState(false);
  const [error, setError] = useState(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [ov, us, gr, ro, po, fn, sc] = await Promise.all([
        iamFetch('/overview'),
        iamFetch('/users').catch(() => []),
        iamFetch('/groups').catch(() => []),
        iamFetch('/roles').catch(() => []),
        iamFetch('/policies').catch(() => []),
        iamFetch('/findings').catch(() => []),
        iamFetch('/scans').catch(() => []),
      ]);
      setOverview(ov);
      setUsers(Array.isArray(us) ? us : us?.items || []);
      setGroups(Array.isArray(gr) ? gr : gr?.items || []);
      setRoles(Array.isArray(ro) ? ro : ro?.items || []);
      setPolicies(Array.isArray(po) ? po : po?.items || []);
      setFindings(Array.isArray(fn) ? fn : fn?.items || []);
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
      await iamFetch('/scans', { method: 'POST', body: JSON.stringify({}) });
      showToast('IAM permission audit scan completed.', 'success');
      await load();
    } catch (err) {
      showToast(err.message, 'error');
    } finally {
      setScanning(false);
    }
  };

  const handleResolveFinding = async (id) => {
    try {
      await iamFetch(`/findings/${encodeURIComponent(id)}/status`, {
        method: 'PATCH',
        body: JSON.stringify({ status: 'RESOLVED' }),
      });
      showToast('IAM finding marked RESOLVED.', 'success');
      await load();
    } catch (err) {
      showToast(err.message, 'error');
    }
  };

  if (loading && !overview) return <LoadingSpinner label="Connecting to IAM Permission Auditor (port 8081)…" />;
  if (error) return <ErrorBanner title="IAM Backend Error (Port 8081)" message={error} onRetry={load} />;

  return (
    <>
      <div className="hero-strip">
        <div>
          <h2>AWS IAM Permission Auditor</h2>
          <p>
            Audits IAM users, groups, roles, policies, MFA enforcement, and least-privilege compliance.
          </p>
        </div>
        <div style={{ display: 'flex', gap: 10 }}>
          <button className="btn btn-secondary" onClick={load} disabled={scanning}><RefreshCw size={14} /> Refresh</button>
          <button className="btn btn-primary" onClick={handleScan} disabled={scanning}>
            <Play size={14} /> {scanning ? 'Auditing IAM…' : 'Start IAM Scan'}
          </button>
        </div>
      </div>

      <ModuleAlertBanner
        openCount={overview?.openFindings ?? findings.filter((f) => f.status === 'OPEN').length}
        moduleLabel="IAM"
      />

      <div className="kpi-grid">
        <StatCard label="IAM Users" value={overview?.totalUsers ?? users.length} icon={Users} accent />
        <StatCard label="IAM Roles" value={overview?.totalRoles ?? roles.length} icon={KeyRound} accent />
        <StatCard label="IAM Policies" value={overview?.totalPolicies ?? policies.length} icon={FileCheck2} />
        <StatCard label="Open Findings" value={overview?.openFindings ?? findings.filter((f) => f.status === 'OPEN').length} icon={ShieldAlert} />
      </div>

      <ModulePostureAndChecks
        moduleLabel="IAM"
        totalResources={(overview?.totalUsers ?? users.length) + (overview?.totalRoles ?? roles.length)}
        openFindings={overview?.openFindings ?? findings.filter((f) => f.status === 'OPEN').length}
        checks={[
          { code: 'IAM-MFA-001', label: 'MFA Enforcement' },
          { code: 'IAM-POL-002', label: 'Overly Permissive Policies' },
          { code: 'IAM-LPR-003', label: 'Excessive Permissions' },
          { code: 'IAM-USR-004', label: 'Unused IAM Accounts' },
          { code: 'IAM-LOG-005', label: 'Suspicious Login Activity' },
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
            <div className="kv-box"><div className="kv-label">Total Groups</div><div className="kv-val">{overview?.totalGroups ?? groups.length}</div></div>
            <div className="kv-box"><div className="kv-label">Critical Findings</div><div className="kv-val">{overview?.criticalFindings ?? 0}</div></div>
            <div className="kv-box"><div className="kv-label">High Risk Findings</div><div className="kv-val">{overview?.highFindings ?? 0}</div></div>
            <div className="kv-box"><div className="kv-label">Last Scan</div><div className="kv-val">{formatDateTime(overview?.lastScanAt)}</div></div>
          </div>
        )}

        {tab === 'Users' && (
          users.length === 0 ? <EmptyState icon={Users} title="No IAM users scanned yet" description="Click 'Start IAM Scan' to audit IAM users." /> : (
            <div className="table-wrap">
              <table className="table">
                <thead><tr><th>Username</th><th>ARN</th><th>MFA Enabled</th><th>Created</th></tr></thead>
                <tbody>
                  {users.map((u, idx) => (
                    <tr key={u.id || u.userName || idx}>
                      <td style={{ fontWeight: 600 }}>{u.userName || u.name}</td>
                      <td className="mono">{u.arn || '—'}</td>
                      <td><StatusBadge status={u.mfaEnabled ? 'ENABLED' : 'NOT_CONFIGURED'} /></td>
                      <td>{formatDateTime(u.createDate || u.createdAt)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        )}

        {tab === 'Groups' && (
          groups.length === 0 ? <EmptyState icon={Users} title="No IAM groups scanned yet" description="Click 'Start IAM Scan' to inspect IAM groups." /> : (
            <div className="table-wrap">
              <table className="table">
                <thead><tr><th>Group Name</th><th>ARN</th><th>Path</th></tr></thead>
                <tbody>
                  {groups.map((g, idx) => (
                    <tr key={g.id || g.groupName || idx}>
                      <td style={{ fontWeight: 600 }}>{g.groupName || g.name}</td>
                      <td className="mono">{g.arn || '—'}</td>
                      <td className="mono">{g.path || '/'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        )}

        {tab === 'Roles' && (
          roles.length === 0 ? <EmptyState icon={KeyRound} title="No IAM roles scanned yet" description="Click 'Start IAM Scan' to inspect IAM roles." /> : (
            <div className="table-wrap">
              <table className="table">
                <thead><tr><th>Role Name</th><th>ARN</th><th>Created</th></tr></thead>
                <tbody>
                  {roles.map((r, idx) => (
                    <tr key={r.id || r.roleName || idx}>
                      <td style={{ fontWeight: 600 }}>{r.roleName || r.name}</td>
                      <td className="mono">{r.arn || '—'}</td>
                      <td>{formatDateTime(r.createDate || r.createdAt)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        )}

        {tab === 'Policies' && (
          policies.length === 0 ? <EmptyState icon={FileCheck2} title="No IAM policies scanned yet" description="Click 'Start IAM Scan' to inspect IAM policies." /> : (
            <div className="table-wrap">
              <table className="table">
                <thead><tr><th>Policy Name</th><th>ARN</th><th>Attachments</th></tr></thead>
                <tbody>
                  {policies.map((p, idx) => (
                    <tr key={p.id || p.policyName || idx}>
                      <td style={{ fontWeight: 600 }}>{p.policyName || p.name}</td>
                      <td className="mono">{p.arn || '—'}</td>
                      <td>{p.attachmentCount ?? '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        )}

        {tab === 'Security Findings' && (
          <ModuleFindingsPanel
            moduleName="IAM"
            findings={findings}
            emptyTitle="No IAM security findings"
            emptyDescription="Run an IAM scan to check for privilege escalation and MFA issues."
            actionLabel="Mark Resolved"
            onMarkInProgress={async (id) => {
              await iamFetch(`/findings/${encodeURIComponent(id)}/status`, { method: 'PATCH', body: JSON.stringify({ status: 'IN_PROGRESS' }) });
              load();
            }}
            onVerifyOrResolve={handleResolveFinding}
          />
        )}

        {tab === 'Scan History' && (
          scans.length === 0 ? <EmptyState icon={History} title="No IAM scans recorded yet" description="Start an IAM scan to record scan history." /> : (
            <div className="table-wrap">
              <table className="table">
                <thead><tr><th>Scan ID</th><th>Status</th><th>Started</th></tr></thead>
                <tbody>
                  {scans.map((s) => (
                    <tr key={s.id || s.scanId}>
                      <td className="mono">{s.scanId || s.id}</td>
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
