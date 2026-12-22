import React, { useEffect, useState, useCallback } from 'react';
import { RefreshCw, Plug, Shield, Info } from 'lucide-react';
import { dashboardApi } from '../api/dashboardApi';
import { StatusBadge, LoadingSpinner, ErrorBanner } from '../components/Common';
import { formatDateTime } from '../utils/formatters';

export function SettingsPage({ showToast }) {
  const [settings, setSettings] = useState(null);
  const [auditLogs, setAuditLogs] = useState([]);
  const [loading, setLoading] = useState(true);
  const [testing, setTesting] = useState(false);
  const [error, setError] = useState(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [s, logs] = await Promise.all([
        dashboardApi.getConnectionSettings(),
        dashboardApi.getAuditLogs(),
      ]);
      setSettings(s);
      setAuditLogs(logs || []);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const handleTestConnection = async () => {
    setTesting(true);
    try {
      const res = await dashboardApi.testConnection();
      showToast(`Connected! ${res.bucketCount} bucket(s) accessible via ${res.dataSource}.`, 'success');
      await load();
    } catch (err) {
      showToast(err.message, 'error');
      await load();
    } finally {
      setTesting(false);
    }
  };

  if (loading) return <LoadingSpinner label="Loading connection settings…" />;
  if (error) return <ErrorBanner title="Settings Error" message={error} onRetry={load} />;

  return (
    <>
      <div className="card">
        <div className="card-header">
          <div>
            <h2 className="card-title">Cloud Connection Settings</h2>
            <p className="card-subtitle">
              Environment-driven AWS SDK v2 configuration. Raw secret keys are never exposed to the browser.
            </p>
          </div>
          <div style={{ display: 'flex', gap: 10 }}>
            <button className="btn btn-secondary" onClick={load} disabled={testing}>
              <RefreshCw size={14} /> Refresh
            </button>
            <button className="btn btn-primary" onClick={handleTestConnection} disabled={testing}>
              {testing ? <span className="spinner spinner-sm" /> : <Plug size={14} />}
              {testing ? 'Testing…' : 'Test S3 Connection'}
            </button>
          </div>
        </div>

        <div className="detail-kv">
          <div className="kv-box"><div className="kv-label">S3 Mode</div><div className="kv-val mono">{settings.s3Mode}</div></div>
          <div className="kv-box"><div className="kv-label">Data Source Label</div><div className="kv-val"><StatusBadge status={settings.dataSource} /></div></div>
          <div className="kv-box"><div className="kv-label">Connection Status</div><div className="kv-val"><StatusBadge status={settings.connectionStatus} /></div></div>
          <div className="kv-box"><div className="kv-label">AWS Region</div><div className="kv-val mono">{settings.region}</div></div>
          <div className="kv-box"><div className="kv-label">Endpoint Override</div><div className="kv-val mono">{settings.endpointUrl || 'Default AWS S3 Endpoint'}</div></div>
          <div className="kv-box"><div className="kv-label">Credential Source</div><div className="kv-val">{settings.credentialSource}</div></div>
          <div className="kv-box"><div className="kv-label">Active Spring Profile</div><div className="kv-val mono">{settings.activeProfile}</div></div>
          <div className="kv-box"><div className="kv-label">Last Verified</div><div className="kv-val">{formatDateTime(settings.lastVerifiedAt)}</div></div>
        </div>

        {settings.lastError && (
          <div className="error-banner" style={{ marginTop: 14 }}>
            <div>
              <strong>Last Connection Error</strong>
              <div style={{ fontSize: 12.5 }}>{settings.lastError}</div>
            </div>
          </div>
        )}

        <div className="info-banner" style={{ marginTop: 16 }}>
          <Info size={16} style={{ flexShrink: 0, marginTop: 2 }} />
          <div style={{ fontSize: 12.5 }}>
            <strong>Switching Modes via Environment Variables:</strong> Set <code className="mono">ADOUD_S3_MODE=localstack</code> (default, connects to{' '}
            <code className="mono">AWS_ENDPOINT_URL=http://localhost:4566</code>), <code className="mono">ADOUD_S3_MODE=aws</code> (uses AWS DefaultCredentialsProvider with read-only IAM policy),
            or <code className="mono">ADOUD_S3_MODE=demo</code> (opt-in simulated dataset clearly labelled in UI).
          </div>
        </div>
      </div>

      <div className="card">
        <div className="card-header">
          <div>
            <h3 className="card-title"><Shield size={15} style={{ verticalAlign: -2, marginRight: 6 }} />Recent Audit Logs</h3>
            <p className="card-subtitle">Tracks scans, connection tests, and verification actions</p>
          </div>
        </div>
        <div className="table-wrap">
          <table className="table">
            <thead>
              <tr>
                <th>Time</th>
                <th>Action</th>
                <th>Resource</th>
                <th>Outcome</th>
                <th>Details</th>
              </tr>
            </thead>
            <tbody>
              {auditLogs.length === 0 ? (
                <tr><td colSpan={5} style={{ textAlign: 'center', color: 'var(--text-muted)' }}>No audit entries yet.</td></tr>
              ) : (
                auditLogs.map((log) => (
                  <tr key={log.id}>
                    <td>{formatDateTime(log.createdAt)}</td>
                    <td className="mono">{log.action}</td>
                    <td className="mono">{log.resourceId || log.resourceType}</td>
                    <td><StatusBadge status={log.outcome} /></td>
                    <td style={{ fontSize: 12.5 }}>{log.details}</td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>
    </>
  );
}
