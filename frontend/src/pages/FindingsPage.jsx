import React, { useEffect, useState, useCallback } from 'react';
import { Link } from 'react-router-dom';
import { Search, ShieldAlert, RefreshCw } from 'lucide-react';
import { dashboardApi } from '../api/dashboardApi';
import {
  SeverityBadge,
  StatusBadge,
  LoadingSpinner,
  ErrorBanner,
  EmptyState,
} from '../components/Common';
import { formatDateTime } from '../utils/formatters';

export function FindingsPage({ showToast }) {
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const [search, setSearch] = useState('');
  const [moduleFilter, setModuleFilter] = useState('ALL');
  const [severity, setSeverity] = useState('ALL');
  const [status, setStatus] = useState('ALL');

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await dashboardApi.getUnifiedFindings({
        module: moduleFilter,
        severity,
        status,
      });
      setItems(Array.isArray(res) ? res : []);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, [moduleFilter, severity, status]);

  useEffect(() => {
    load();
  }, [load]);

  const handleStatusChange = async (findingId, nextStatus) => {
    try {
      await dashboardApi.updateUnifiedFindingStatus(findingId, nextStatus);
      if (showToast) showToast(`Finding ${findingId} marked ${nextStatus}.`, 'success');
      await load();
    } catch (err) {
      if (showToast) showToast(err.message, 'error');
    }
  };

  const filtered = items.filter((f) => {
    if (!search.trim()) return true;
    const q = search.trim().toLowerCase();
    return (
      (f.title || '').toLowerCase().includes(q) ||
      (f.findingId || '').toLowerCase().includes(q) ||
      (f.resourceName || '').toLowerCase().includes(q) ||
      (f.moduleName || '').toLowerCase().includes(q)
    );
  });

  if (loading && items.length === 0) return <LoadingSpinner label="Aggregating security findings across all 5 modules…" />;
  if (error) return <ErrorBanner title="Findings Error" message={error} onRetry={load} />;

  return (
    <div className="card">
      <div className="card-header">
        <div>
          <h2 className="card-title">Centralized Security Findings ({filtered.length})</h2>
          <p className="card-subtitle">
            Unified security findings aggregated live across S3, EC2, IAM, CloudTrail, and CloudWatch
          </p>
        </div>
        <button className="btn btn-secondary btn-sm" onClick={load}>
          <RefreshCw size={13} /> Refresh
        </button>
      </div>

      <div className="filter-bar">
        <div className="search-wrap">
          <Search size={15} />
          <input
            className="input"
            placeholder="Search finding title, resource, module, or ID…"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
        </div>
        <select className="select" value={moduleFilter} onChange={(e) => setModuleFilter(e.target.value)}>
          <option value="ALL">Module: All (5)</option>
          <option value="S3">S3</option>
          <option value="EC2">EC2</option>
          <option value="IAM">IAM</option>
          <option value="CLOUDTRAIL">CloudTrail</option>
          <option value="CLOUDWATCH">CloudWatch</option>
        </select>
        <select className="select" value={severity} onChange={(e) => setSeverity(e.target.value)}>
          <option value="ALL">Severity: All</option>
          <option value="CRITICAL">Critical</option>
          <option value="HIGH">High</option>
          <option value="MEDIUM">Medium</option>
          <option value="LOW">Low</option>
        </select>
        <select className="select" value={status} onChange={(e) => setStatus(e.target.value)}>
          <option value="ALL">Status: All</option>
          <option value="OPEN">Open</option>
          <option value="IN_PROGRESS">In Progress</option>
          <option value="RESOLVED">Resolved</option>
        </select>
      </div>

      {filtered.length === 0 ? (
        <EmptyState
          icon={ShieldAlert}
          title="No security findings found"
          description="Run scans from Overview or individual module pages to populate findings."
        />
      ) : (
        <div className="table-wrap">
          <table className="table">
            <thead>
              <tr>
                <th>Finding ID</th>
                <th>Module</th>
                <th>Resource</th>
                <th>Title</th>
                <th>Recommendation &amp; Steps</th>
                <th>Severity</th>
                <th>Status</th>
                <th>Detected</th>
                <th>Action</th>
              </tr>
            </thead>
            <tbody>
              {filtered.map((f) => (
                <tr key={f.findingId}>
                  <td className="mono">{f.findingId}</td>
                  <td><span className="badge badge-neutral">{f.moduleName}</span></td>
                  <td className="mono">{f.resourceName || f.resourceId}</td>
                  <td style={{ fontWeight: 600 }}>{f.title}</td>
                  <td style={{ maxWidth: 320 }}>
                    <div style={{ fontSize: 12.5, fontWeight: 600 }}>{f.recommendation || 'Review security configuration.'}</div>
                    {f.remediationSteps && (
                      <details style={{ marginTop: 4 }}>
                        <summary style={{ fontSize: 11.5, color: 'var(--deep-orange)', cursor: 'pointer' }}>
                          Remediation steps
                        </summary>
                        <pre style={{ margin: '6px 0 0', whiteSpace: 'pre-wrap', fontSize: 11.5, color: 'var(--text-muted)', fontFamily: 'inherit' }}>
                          {f.remediationSteps}
                        </pre>
                      </details>
                    )}
                  </td>
                  <td><SeverityBadge severity={f.severity} /></td>
                  <td><StatusBadge status={f.status} /></td>
                  <td>{formatDateTime(f.detectedAt)}</td>
                  <td>
                    {f.s3NumericId ? (
                      <Link to={`/findings/${f.s3NumericId}`} className="btn btn-primary btn-sm">
                        View &amp; Verify
                      </Link>
                    ) : f.status !== 'RESOLVED' ? (
                      <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
                        {f.status !== 'IN_PROGRESS' && (
                          <button className="btn btn-secondary btn-sm" onClick={() => handleStatusChange(f.findingId, 'IN_PROGRESS')}>
                            In Progress
                          </button>
                        )}
                        <button className="btn btn-primary btn-sm" onClick={() => handleStatusChange(f.findingId, 'RESOLVED')}>
                          Resolve
                        </button>
                      </div>
                    ) : (
                      <span style={{ fontSize: 12, color: 'var(--text-muted)' }}>Resolved</span>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
