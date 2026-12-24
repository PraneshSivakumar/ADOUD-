import React, { useEffect, useState, useCallback } from 'react';
import { Link } from 'react-router-dom';
import {
  Database,
  ShieldCheck,
  Globe,
  Lock,
  GitBranch,
  FileText,
  ShieldAlert,
  Clock,
  Search,
  RefreshCw,
  Play,
  ArrowUpDown,
  AlertTriangle,
} from 'lucide-react';
import { ResponsiveContainer, PieChart, Pie, Cell, Tooltip, Legend } from 'recharts';
import { s3Api } from '../api/s3Api';
import {
  StatCard,
  StatusBadge,
  LoadingSpinner,
  ErrorBanner,
  EmptyState,
} from '../components/Common';
import { formatDateTime } from '../utils/formatters';

export function S3OverviewPage({ showToast, onMetaChange }) {
  const [overview, setOverview] = useState(null);
  const [bucketsPage, setBucketsPage] = useState({ items: [], page: 0, size: 10, totalItems: 0, totalPages: 0 });
  const [loading, setLoading] = useState(true);
  const [scanningAll, setScanningAll] = useState(false);
  const [scanningBucket, setScanningBucket] = useState(null);
  const [error, setError] = useState(null);

  const [search, setSearch] = useState('');
  const [securityFilter, setSecurityFilter] = useState('ALL');
  const [encryptionFilter, setEncryptionFilter] = useState('ALL');
  const [versioningFilter, setVersioningFilter] = useState('ALL');
  const [loggingFilter, setLoggingFilter] = useState('ALL');
  const [sortBy, setSortBy] = useState('riskScore');
  const [sortDir, setSortDir] = useState('desc');
  const [page, setPage] = useState(0);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [ov, bp] = await Promise.all([
        s3Api.getOverview(),
        s3Api.listBuckets({
          search,
          securityStatus: securityFilter,
          encryptionStatus: encryptionFilter,
          versioningStatus: versioningFilter,
          loggingStatus: loggingFilter,
          sortBy,
          sortDir,
          page,
          size: 10,
        }),
      ]);
      setOverview(ov);
      setBucketsPage(bp);
      if (onMetaChange) onMetaChange({ dataSource: ov.dataSource, demoMode: ov.demoMode });
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, [search, securityFilter, encryptionFilter, versioningFilter, loggingFilter, sortBy, sortDir, page, onMetaChange]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleScanAll = async () => {
    setScanningAll(true);
    try {
      const res = await s3Api.scanAll();
      showToast(
        `Scan ${res.status}: ${res.bucketsScanned} bucket(s) scanned, ${res.findingsDetected} open finding(s).`,
        'success'
      );
      await loadData();
    } catch (err) {
      showToast(err.message, 'error');
    } finally {
      setScanningAll(false);
    }
  };

  const handleScanBucket = async (bucketName) => {
    setScanningBucket(bucketName);
    try {
      const res = await s3Api.scanBucket(bucketName);
      showToast(`Re-scanned '${bucketName}': ${res.findingsDetected} open finding(s).`, 'success');
      await loadData();
    } catch (err) {
      showToast(err.message, 'error');
    } finally {
      setScanningBucket(null);
    }
  };

  const toggleSort = (col) => {
    if (sortBy === col) {
      setSortDir((d) => (d === 'asc' ? 'desc' : 'asc'));
    } else {
      setSortBy(col);
      setSortDir('asc');
    }
    setPage(0);
  };

  if (loading && !overview) return <LoadingSpinner label="Loading S3 Security Auditor…" />;
  if (error) return <ErrorBanner title="S3 Auditor Error" message={error} onRetry={loadData} />;

  const postureData = overview
    ? [
        { name: 'Secure', value: overview.secureBuckets, color: '#059669' },
        { name: 'At Risk', value: Math.max(0, overview.totalBuckets - overview.secureBuckets), color: '#AB3F05' },
      ].filter((d) => d.value > 0)
    : [];

  return (
    <>
      <div className="hero-strip">
        <div>
          <h2>Amazon S3 Security Auditor</h2>
          <p>
            Connection status: <strong>{overview.connectionStatus}</strong> · Source:{' '}
            <strong>{overview.dataSource}</strong>
            {overview.connectionMessage ? ` — ${overview.connectionMessage}` : ''}
          </p>
        </div>
        <div style={{ display: 'flex', gap: 10 }}>
          <button className="btn btn-secondary" onClick={loadData} disabled={scanningAll}>
            <RefreshCw size={14} /> Refresh
          </button>
          <button className="btn btn-primary" onClick={handleScanAll} disabled={scanningAll}>
            {scanningAll ? <span className="spinner spinner-sm" /> : <Play size={14} />}
            {scanningAll ? 'Scanning All…' : 'Scan All Buckets'}
          </button>
        </div>
      </div>

      {/* 8 S3 Overview KPI Cards */}
      {(overview.connectionStatus === 'DISCONNECTED' || overview.connectionStatus === 'ERROR') && (
        <div className="error-banner">
          <AlertTriangle size={18} style={{ flexShrink: 0, marginTop: 2 }} />
          <div>
            <strong>S3 Connection Error ({overview.connectionStatus})</strong>
            <div style={{ fontSize: 12.5, marginTop: 2 }}>
              {overview.connectionMessage || 'Unable to reach S3 endpoint. Start LocalStack / Virtual Cloud on port 4566 and click Refresh.'}
            </div>
          </div>
        </div>
      )}

      {overview.openFindings > 0 && (
        <div className="error-banner" style={{ justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 12 }}>
          <div style={{ display: 'flex', alignItems: 'flex-start', gap: 10 }}>
            <ShieldAlert size={18} style={{ flexShrink: 0, marginTop: 2 }} />
            <div>
              <strong>{overview.openFindings} Open Security Issue(s) Detected</strong>
              <div style={{ fontSize: 12.5, marginTop: 2 }}>
                Click <strong>View &amp; Resolve Issues</strong> to inspect evidence, follow step-by-step fixes, and verify remediation.
              </div>
            </div>
          </div>
          <Link to="/findings" className="btn btn-primary btn-sm">
            View &amp; Resolve Issues
          </Link>
        </div>
      )}

      <div className="kpi-grid">
        <StatCard label="Total Buckets" value={overview.totalBuckets} icon={Database} accent />
        <StatCard label="Secure Buckets" value={overview.secureBuckets} icon={ShieldCheck} accent />
        <StatCard label="Potentially Public" value={overview.potentiallyPublicBuckets} icon={Globe} />
        <StatCard label="Encryption Issues" value={overview.encryptionIssues} icon={Lock} />
        <StatCard label="Without Versioning" value={overview.versioningDisabled} icon={GitBranch} />
        <StatCard label="Logging Disabled" value={overview.loggingDisabled} icon={FileText} />
        <StatCard
          label="Open Security Findings"
          value={overview.openFindings}
          meta={`${overview.resolvedFindings} resolved`}
          icon={ShieldAlert}
        />
        <StatCard
          label="Latest Scan Time"
          value={overview.latestScanTime ? formatDateTime(overview.latestScanTime) : 'Never'}
          meta={overview.dataSource}
          icon={Clock}
        />
      </div>

      {/* Posture chart + Quick info */}
      {overview.totalBuckets > 0 && (
        <div className="two-col">
          <div className="card">
            <h3 className="card-title">Bucket Security Posture</h3>
            <p className="card-subtitle">Proportion of fully secure buckets versus buckets with open findings</p>
            <div style={{ width: '100%', height: 220, marginTop: 8 }}>
              <ResponsiveContainer>
                <PieChart>
                  <Pie
                    data={postureData}
                    dataKey="value"
                    nameKey="name"
                    cx="50%"
                    cy="50%"
                    innerRadius={56}
                    outerRadius={82}
                    paddingAngle={3}
                  >
                    {postureData.map((entry) => (
                      <Cell key={entry.name} fill={entry.color} />
                    ))}
                  </Pie>
                  <Tooltip />
                  <Legend />
                </PieChart>
              </ResponsiveContainer>
            </div>
          </div>

          <div className="card" style={{ display: 'flex', flexDirection: 'column', justifyContent: 'center', gap: 10 }}>
            <h3 className="card-title">Six Active S3 Security Checks</h3>
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 8, fontSize: 12.5 }}>
              <div className="kv-box"><div className="kv-label">S3-PAB-001</div><div className="kv-val">Block Public Access</div></div>
              <div className="kv-box"><div className="kv-label">S3-POL-001</div><div className="kv-val">Bucket Policy Analysis</div></div>
              <div className="kv-box"><div className="kv-label">S3-ACL-001</div><div className="kv-val">ACL Permission Grants</div></div>
              <div className="kv-box"><div className="kv-label">S3-ENC-001</div><div className="kv-val">Default Encryption</div></div>
              <div className="kv-box"><div className="kv-label">S3-VER-001</div><div className="kv-val">Bucket Versioning</div></div>
              <div className="kv-box"><div className="kv-label">S3-LOG-001</div><div className="kv-val">Server Access Logging</div></div>
            </div>
          </div>
        </div>
      )}

      {/* Bucket Listing Table */}
      <div className="card">
        <div className="card-header">
          <div>
            <h3 className="card-title">S3 Bucket Inventory ({bucketsPage.totalItems})</h3>
            <p className="card-subtitle">Click a bucket name to inspect all 10 configuration and security tabs</p>
          </div>
        </div>

        <div className="filter-bar">
          <div className="search-wrap">
            <Search size={15} />
            <input
              className="input"
              placeholder="Search bucket name…"
              value={search}
              onChange={(e) => { setSearch(e.target.value); setPage(0); }}
            />
          </div>
          <select className="select" value={securityFilter} onChange={(e) => { setSecurityFilter(e.target.value); setPage(0); }}>
            <option value="ALL">Security: All</option>
            <option value="SECURE">Secure</option>
            <option value="AT_RISK">At Risk</option>
            <option value="NEEDS_REVIEW">Needs Review</option>
          </select>
          <select className="select" value={encryptionFilter} onChange={(e) => { setEncryptionFilter(e.target.value); setPage(0); }}>
            <option value="ALL">Encryption: All</option>
            <option value="ENABLED">Enabled</option>
            <option value="NOT_CONFIGURED">Not Configured</option>
          </select>
          <select className="select" value={versioningFilter} onChange={(e) => { setVersioningFilter(e.target.value); setPage(0); }}>
            <option value="ALL">Versioning: All</option>
            <option value="Enabled">Enabled</option>
            <option value="Suspended">Suspended</option>
            <option value="NOT_CONFIGURED">Not Configured</option>
          </select>
          <select className="select" value={loggingFilter} onChange={(e) => { setLoggingFilter(e.target.value); setPage(0); }}>
            <option value="ALL">Logging: All</option>
            <option value="ENABLED">Enabled</option>
            <option value="NOT_CONFIGURED">Not Configured</option>
          </select>
        </div>

        {bucketsPage.items.length === 0 ? (
          <EmptyState
            icon={Database}
            title={overview.totalBuckets === 0 ? 'No S3 buckets scanned yet' : 'No buckets match your filters'}
            description={
              overview.totalBuckets === 0
                ? 'Click "Scan All Buckets" to fetch buckets from your configured S3 endpoint (LocalStack or AWS).'
                : 'Try adjusting your search query or status filters.'
            }
            action={
              overview.totalBuckets === 0 && (
                <button className="btn btn-primary" onClick={handleScanAll} disabled={scanningAll}>
                  <Play size={14} /> Scan All Buckets
                </button>
              )
            }
          />
        ) : (
          <>
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr>
                    <th className="sortable" onClick={() => toggleSort('bucketName')}>
                      Bucket Name <ArrowUpDown size={11} />
                    </th>
                    <th className="sortable" onClick={() => toggleSort('region')}>Region</th>
                    <th>Creation Date</th>
                    <th>Public Access</th>
                    <th>Encryption</th>
                    <th>Versioning</th>
                    <th>Logging</th>
                    <th className="sortable" onClick={() => toggleSort('securityStatus')}>Security</th>
                    <th className="sortable" onClick={() => toggleSort('openFindingsCount')}>Findings</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {bucketsPage.items.map((b) => (
                    <tr key={b.id}>
                      <td>
                        <Link
                          to={`/s3/buckets/${encodeURIComponent(b.bucketName)}`}
                          className="mono"
                          style={{ fontWeight: 600, color: 'var(--deep-orange)' }}
                        >
                          {b.bucketName}
                        </Link>
                      </td>
                      <td>{b.region || '—'}</td>
                      <td>{formatDateTime(b.creationDate)}</td>
                      <td><StatusBadge status={b.publicAccessStatus} /></td>
                      <td>
                        <StatusBadge status={b.encryptionStatus} />
                        {b.encryptionType && (
                          <div style={{ fontSize: 11, color: 'var(--text-muted)', marginTop: 2 }}>
                            {b.encryptionType}
                          </div>
                        )}
                      </td>
                      <td><StatusBadge status={b.versioningStatus} /></td>
                      <td><StatusBadge status={b.loggingStatus} /></td>
                      <td><StatusBadge status={b.securityStatus} /></td>
                      <td><strong>{b.openFindingsCount}</strong></td>
                      <td>
                        <div style={{ display: 'flex', gap: 6 }}>
                          <button
                            className="btn btn-secondary btn-sm"
                            disabled={scanningBucket === b.bucketName}
                            onClick={() => handleScanBucket(b.bucketName)}
                          >
                            {scanningBucket === b.bucketName ? '…' : 'Scan'}
                          </button>
                          <Link
                            to={`/s3/buckets/${encodeURIComponent(b.bucketName)}`}
                            className="btn btn-ghost btn-sm"
                          >
                            Inspect
                          </Link>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="pagination">
              <span>
                Page {bucketsPage.page + 1} of {Math.max(1, bucketsPage.totalPages)} · {bucketsPage.totalItems} bucket(s)
              </span>
              <div style={{ display: 'flex', gap: 8 }}>
                <button
                  className="btn btn-secondary btn-sm"
                  disabled={page === 0}
                  onClick={() => setPage((p) => Math.max(0, p - 1))}
                >
                  Previous
                </button>
                <button
                  className="btn btn-secondary btn-sm"
                  disabled={page + 1 >= bucketsPage.totalPages}
                  onClick={() => setPage((p) => p + 1)}
                >
                  Next
                </button>
              </div>
            </div>
          </>
        )}
      </div>
    </>
  );
}
