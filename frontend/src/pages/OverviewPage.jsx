import React, { useEffect, useState, useCallback } from 'react';
import { Link } from 'react-router-dom';
import {
  Cloud,
  Database,
  Server,
  KeyRound,
  ShieldAlert,
  Flame,
  AlertTriangle,
  AlertCircle,
  RefreshCw,
  Play,
  ArrowRight,
} from 'lucide-react';
import {
  ResponsiveContainer,
  BarChart,
  Bar,
  XAxis,
  YAxis,
  Tooltip,
  Cell,
  CartesianGrid,
} from 'recharts';
import { dashboardApi } from '../api/dashboardApi';
import { s3Api } from '../api/s3Api';
import {
  StatCard,
  SeverityBadge,
  StatusBadge,
  LoadingSpinner,
  ErrorBanner,
  EmptyState,
} from '../components/Common';
import { ServiceCard } from '../components/ServiceCard';
import { formatDateTime, formatDuration } from '../utils/formatters';

const SEV_COLORS = {
  CRITICAL: '#991B1B',
  HIGH: '#AB3F05',
  MEDIUM: '#EC9209',
  LOW: '#887262',
  INFORMATIONAL: '#3B82F6',
};

export function OverviewPage({ showToast, onMetaChange }) {
  const [overview, setOverview] = useState(null);
  const [summary, setSummary] = useState(null);
  const [services, setServices] = useState([]);
  const [alerts, setAlerts] = useState([]);
  const [scans, setScans] = useState([]);
  const [loading, setLoading] = useState(true);
  const [scanning, setScanning] = useState(false);
  const [scanningModule, setScanningModule] = useState(null);
  const [error, setError] = useState(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [ov, sum, svc, al, sc] = await Promise.all([
        dashboardApi.getOverview(),
        dashboardApi.getSecuritySummary(),
        dashboardApi.getServiceStatus(),
        dashboardApi.getRecentAlerts(),
        dashboardApi.getScanHistory({ page: 0, size: 8 }),
      ]);
      setOverview(ov);
      setSummary(sum);
      setServices(svc || []);
      setAlerts(al || []);
      setScans(sc?.items || []);
      if (onMetaChange) onMetaChange({ dataSource: ov.dataSource, demoMode: ov.demoMode });
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, [onMetaChange]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleScanAll = async () => {
    setScanning(true);
    try {
      const res = await dashboardApi.runAllScans();
      const okCount = (res.moduleResults || []).filter((m) => m.status === 'COMPLETED').length;
      showToast(
        `All-module scan ${res.overallStatus}: ${okCount}/${(res.moduleResults || []).length} modules completed.`,
        res.overallStatus === 'FAILED' ? 'error' : 'success'
      );
      await loadData();
    } catch (err) {
      showToast(err.message, 'error');
    } finally {
      setScanning(false);
    }
  };

  const handleScanModule = async (moduleKey) => {
    setScanningModule(moduleKey);
    try {
      const res = await dashboardApi.runModuleScan(moduleKey);
      const outcome = res.moduleResults?.[0];
      showToast(
        outcome?.message || `${moduleKey.toUpperCase()} scan ${res.overallStatus}`,
        res.overallStatus === 'COMPLETED' ? 'success' : 'error'
      );
      await loadData();
    } catch (err) {
      showToast(err.message, 'error');
    } finally {
      setScanningModule(null);
    }
  };

  if (loading) return <LoadingSpinner label="Loading centralized dashboard…" />;
  if (error) return <ErrorBanner title="Dashboard Error" message={error} onRetry={loadData} />;

  const chartData = (summary?.distribution || []).map((d) => ({
    name: d.severity,
    total: d.count,
    open: d.openCount,
  }));

  const s3Service = services.find((s) => s.serviceKey === 's3');
  const s3Disconnected = s3Service?.status === 'DISCONNECTED';

  return (
    <>
      {s3Disconnected && (
        <div className="error-banner" style={{ flexDirection: 'column', gap: 10 }}>
          <div>
            <strong style={{ fontSize: 14, display: 'block', marginBottom: 4 }}>
              Service Alert: Amazon S3 Auditor Cannot Connect ({s3Service.status})
            </strong>
            <span style={{ fontSize: 12.5 }}>{s3Service.statusNote}</span>
          </div>
          <div style={{ fontSize: 12.5, background: 'rgba(255,255,255,0.7)', padding: '10px 12px', borderRadius: 8, width: '100%' }}>
            <strong>Step-by-Step Fix:</strong>
            <ol style={{ margin: '6px 0 0', paddingLeft: 18, lineHeight: 1.7 }}>
              <li>Start LocalStack (<code className="mono">docker compose up -d postgres localstack</code>) OR switch to your Real AWS Account.</li>
              <li>Go to <Link to="/login" style={{ textDecoration: 'underline', fontWeight: 700 }}>Cloud Sign-In</Link> or <Link to="/settings" style={{ textDecoration: 'underline', fontWeight: 700 }}>Settings</Link> and click <strong>Test S3 Connection</strong>.</li>
              <li>Return here and click <strong>Run S3 Security Scan</strong>.</li>
            </ol>
          </div>
        </div>
      )}
      <div className="hero-strip">
        <div>
          <h2>Centralized Cloud Security Overview</h2>
          <p>
            Unified visibility across all five ADOUD security modules (S3, EC2, IAM, CloudTrail, CloudWatch).
          </p>
        </div>
        <div style={{ display: 'flex', gap: 10 }}>
          <button className="btn btn-secondary" onClick={loadData} disabled={scanning}>
            <RefreshCw size={14} /> Refresh
          </button>
          <button className="btn btn-primary" onClick={handleScanAll} disabled={scanning}>
            {scanning ? <span className="spinner spinner-sm" /> : <Play size={14} />}
            {scanning ? 'Running All 5 Scans…' : 'Run All Security Scans'}
          </button>
        </div>
      </div>

      {/* 8 Summary Cards */}
      <div className="kpi-grid">
        <StatCard
          label="Total Cloud Resources"
          value={overview.totalCloudResources}
          meta="Across connected AWS modules"
          icon={Cloud}
          accent
        />
        <StatCard
          label="Total S3 Buckets"
          value={overview.totalS3Buckets}
          meta={`Latest scan: ${formatDateTime(overview.latestScanTime)}`}
          icon={Database}
          accent
        />
        <StatCard
          label="Total EC2 Instances"
          unavailable={overview.totalEc2Instances === null}
          value={overview.totalEc2Instances}
          meta={overview.totalEc2Instances === null ? 'EC2 module not connected' : 'Monitored EC2 instances'}
          icon={Server}
        />
        <StatCard
          label="Total IAM Identities"
          unavailable={overview.totalIamIdentities === null}
          value={overview.totalIamIdentities}
          meta={overview.totalIamIdentities === null ? 'IAM module not connected' : 'Audited IAM users & roles'}
          icon={KeyRound}
        />
        <StatCard
          label="Total Security Findings"
          value={overview.totalSecurityFindings}
          meta={`${overview.openSecurityFindings} open · ${overview.resolvedFindings} resolved`}
          icon={ShieldAlert}
        />
        <StatCard
          label="Critical Findings"
          value={overview.criticalFindings}
          meta="Open critical risks"
          icon={Flame}
        />
        <StatCard
          label="High Risk Findings"
          value={overview.highFindings}
          meta="Open high-severity risks"
          icon={AlertTriangle}
        />
        <StatCard
          label="Medium Risk Findings"
          value={overview.mediumFindings}
          meta="Open medium-severity risks"
          icon={AlertCircle}
        />
      </div>

      {/* 5 Service Overview Cards */}
      <div className="card">
        <div className="card-header">
          <div>
            <h3 className="card-title">AWS Service Modules</h3>
            <p className="card-subtitle">Status and resource telemetry for all five ADOUD security services</p>
          </div>
        </div>
        <div className="service-grid">
          {services.map((svc) => (
            <ServiceCard
              key={svc.serviceKey}
              service={svc}
              onScan={handleScanModule}
              scanning={scanningModule === svc.serviceKey || scanning}
            />
          ))}
        </div>
      </div>

      {/* Security Overview + Recent Alerts */}
      <div className="two-col">
        <div className="card">
          <div className="card-header">
            <div>
              <h3 className="card-title">Security Findings Distribution</h3>
              <p className="card-subtitle">
                {summary.totalFindings} total · {summary.openFindings} open · {summary.resolvedFindings} resolved
              </p>
            </div>
            <Link to="/findings" className="btn btn-ghost btn-sm">
              All Findings <ArrowRight size={13} />
            </Link>
          </div>

          <div style={{ display: 'flex', flexWrap: 'wrap', gap: 10, marginBottom: 16 }}>
            <span className="badge badge-critical">Critical: {summary.criticalFindings}</span>
            <span className="badge badge-high">High: {summary.highFindings}</span>
            <span className="badge badge-medium">Medium: {summary.mediumFindings}</span>
            <span className="badge badge-low">Low: {summary.lowFindings}</span>
            <span className="badge badge-success">Resolved: {summary.resolvedFindings}</span>
            <span className="badge badge-neutral">Open: {summary.openFindings}</span>
          </div>

          {summary.totalFindings === 0 ? (
            <EmptyState
              icon={ShieldAlert}
              title="No security findings recorded yet"
              description="Run an S3 security scan to inspect your buckets and populate severity metrics."
            />
          ) : (
            <div style={{ width: '100%', height: 260 }}>
              <ResponsiveContainer>
                <BarChart data={chartData} margin={{ top: 10, right: 12, left: -12, bottom: 5 }}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#EDE4D7" />
                  <XAxis dataKey="name" tick={{ fontSize: 11, fill: '#5C4E44' }} />
                  <YAxis allowDecimals={false} tick={{ fontSize: 11, fill: '#5C4E44' }} />
                  <Tooltip
                    contentStyle={{
                      background: '#FFFFFF',
                      border: '1px solid #E5D9C7',
                      borderRadius: 8,
                      fontSize: 12,
                    }}
                  />
                  <Bar dataKey="open" name="Open Findings" radius={[6, 6, 0, 0]}>
                    {chartData.map((entry) => (
                      <Cell key={entry.name} fill={SEV_COLORS[entry.name] || '#EC9209'} />
                    ))}
                  </Bar>
                </BarChart>
              </ResponsiveContainer>
            </div>
          )}
        </div>

        <div className="card">
          <div className="card-header">
            <div>
              <h3 className="card-title">Recent Security Alerts</h3>
              <p className="card-subtitle">Latest findings across active modules</p>
            </div>
            <Link to="/findings" className="btn btn-ghost btn-sm">
              View All <ArrowRight size={13} />
            </Link>
          </div>

          {alerts.length === 0 ? (
            <EmptyState
              icon={ShieldAlert}
              title="No recent alerts"
              description="Security alerts generated by S3 scans will appear here."
            />
          ) : (
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr>
                    <th>Finding</th>
                    <th>Resource</th>
                    <th>Severity</th>
                    <th>Status</th>
                    <th></th>
                  </tr>
                </thead>
                <tbody>
                  {alerts.slice(0, 6).map((a) => (
                    <tr key={a.id}>
                      <td>
                        <div style={{ fontWeight: 600 }}>{a.title}</div>
                        <div style={{ fontSize: 11.5, color: 'var(--text-muted)' }}>
                          {a.service} · {formatDateTime(a.detectedAt)}
                        </div>
                      </td>
                      <td className="mono">{a.resourceId}</td>
                      <td>
                        <SeverityBadge severity={a.severity} />
                      </td>
                      <td>
                        <StatusBadge status={a.status} />
                      </td>
                      <td>
                        {a.s3FindingId && (
                          <Link to={`/findings/${a.s3FindingId}`} className="btn btn-ghost btn-sm">
                            Details
                          </Link>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      </div>

      {/* Scan History */}
      <div className="card">
        <div className="card-header">
          <div>
            <h3 className="card-title">Recent Scan History</h3>
            <p className="card-subtitle">Audit log of full scans, single-bucket scans, and fix verifications</p>
          </div>
          <Link to="/scans" className="btn btn-ghost btn-sm">
            Full History <ArrowRight size={13} />
          </Link>
        </div>

        {scans.length === 0 ? (
          <EmptyState
            icon={Database}
            title="No scans executed yet"
            description="Click 'Run S3 Security Scan' above to trigger your first scan."
          />
        ) : (
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr>
                  <th>Scan ID</th>
                  <th>Service</th>
                  <th>Type</th>
                  <th>Resource</th>
                  <th>Scan Date</th>
                  <th>Status</th>
                  <th>Findings</th>
                  <th>Duration</th>
                </tr>
              </thead>
              <tbody>
                {scans.map((sc) => (
                  <tr key={sc.id}>
                    <td className="mono" style={{ fontWeight: 600 }}>{sc.scanCode}</td>
                    <td>{sc.service}</td>
                    <td>{sc.scanType.replace(/_/g, ' ')}</td>
                    <td className="mono">{sc.targetBucket || 'All Buckets'}</td>
                    <td>{formatDateTime(sc.startedAt)}</td>
                    <td><StatusBadge status={sc.status} /></td>
                    <td>{sc.findingsDetected}</td>
                    <td>{formatDuration(sc.durationMs)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </>
  );
}
