import React, { useEffect, useState, useCallback } from 'react';
import { Lightbulb, RefreshCw, Search, ChevronDown, ChevronUp } from 'lucide-react';
import { apiRequest } from '../api/client';
import { SeverityBadge, StatusBadge, LoadingSpinner, ErrorBanner, EmptyState } from '../components/Common';
import { formatDateTime } from '../utils/formatters';

export function RecommendationsPage() {
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const [search, setSearch] = useState('');
  const [moduleFilter, setModuleFilter] = useState('ALL');
  const [severity, setSeverity] = useState('ALL');
  const [status, setStatus] = useState('ALL');
  const [expandedId, setExpandedId] = useState(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const qs = new URLSearchParams();
      if (moduleFilter !== 'ALL') qs.set('module', moduleFilter);
      if (severity !== 'ALL') qs.set('severity', severity);
      if (status !== 'ALL') qs.set('status', status);
      const suffix = qs.toString() ? `?${qs.toString()}` : '';
      const res = await apiRequest(`/recommendations${suffix}`);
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

  const filtered = items.filter((r) => {
    if (!search.trim()) return true;
    const q = search.trim().toLowerCase();
    return (
      (r.title || '').toLowerCase().includes(q) ||
      (r.resourceId || '').toLowerCase().includes(q) ||
      (r.moduleName || '').toLowerCase().includes(q) ||
      (r.recommendation || '').toLowerCase().includes(q)
    );
  });

  if (loading && items.length === 0) {
    return <LoadingSpinner label="Generating recommendations across all 5 modules…" />;
  }
  if (error) return <ErrorBanner title="Recommendations Error" message={error} onRetry={load} />;

  return (
    <div className="card">
      <div className="card-header">
        <div>
          <h2 className="card-title">Centralized Security Recommendations ({filtered.length})</h2>
          <p className="card-subtitle">
            Common Recommendation Engine output across S3, EC2, IAM, CloudTrail, and CloudWatch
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
            placeholder="Search resource, issue, module, or recommendation…"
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
          icon={Lightbulb}
          title="No recommendations generated yet"
          description="Run scans across S3, EC2, IAM, CloudTrail, or CloudWatch to generate actionable fix recommendations."
        />
      ) : (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
          {filtered.map((r) => {
            const isOpen = expandedId === r.id;
            const steps = (r.remediationSteps || '')
              .split('\n')
              .map((s) => s.trim())
              .filter(Boolean);

            return (
              <div key={r.id} className="kv-box" style={{ padding: 16 }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', flexWrap: 'wrap', gap: 10 }}>
                  <div>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 8, flexWrap: 'wrap' }}>
                      <span className="badge badge-neutral">{r.moduleName}</span>
                      <span className="mono" style={{ fontSize: 12, color: 'var(--text-muted)' }}>
                        {r.resourceId || '—'}
                      </span>
                      <SeverityBadge severity={r.severity} />
                      <StatusBadge status={r.status} />
                    </div>
                    <h3 style={{ margin: '8px 0 4px', fontSize: 15.5 }}>{r.title}</h3>
                    <div style={{ fontSize: 13, color: 'var(--text-secondary)' }}>
                      <strong>Recommended Fix:</strong> {r.recommendation}
                    </div>
                    <div style={{ fontSize: 11.5, color: 'var(--text-muted)', marginTop: 4 }}>
                      Detected: {formatDateTime(r.detectedAt)}
                    </div>
                  </div>

                  {steps.length > 0 && (
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      onClick={() => setExpandedId(isOpen ? null : r.id)}
                    >
                      {isOpen ? <ChevronUp size={14} /> : <ChevronDown size={14} />}
                      {isOpen ? 'Hide Steps' : `Step-by-Step Fix (${steps.length})`}
                    </button>
                  )}
                </div>

                {isOpen && steps.length > 0 && (
                  <div style={{ marginTop: 14, paddingTop: 12, borderTop: '1px solid var(--border)', display: 'flex', flexDirection: 'column', gap: 8 }}>
                    {steps.map((step, idx) => (
                      <div
                        key={idx}
                        style={{
                          display: 'flex',
                          alignItems: 'flex-start',
                          gap: 10,
                          padding: '9px 12px',
                          background: 'var(--bg-page)',
                          border: '1px solid var(--border)',
                          borderRadius: 8,
                        }}
                      >
                        <span
                          style={{
                            width: 22,
                            height: 22,
                            borderRadius: '50%',
                            background: 'var(--brand-gradient)',
                            color: '#161311',
                            fontWeight: 800,
                            fontSize: 11.5,
                            display: 'grid',
                            placeItems: 'center',
                            flexShrink: 0,
                          }}
                        >
                          {idx + 1}
                        </span>
                        <span style={{ fontSize: 13 }}>{step.replace(/^\d+\.\s*/, '')}</span>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
