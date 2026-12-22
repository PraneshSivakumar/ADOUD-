import React, { useEffect, useState, useCallback } from 'react';
import { History, RefreshCw } from 'lucide-react';
import { s3Api } from '../api/s3Api';
import { StatusBadge, LoadingSpinner, ErrorBanner, EmptyState } from '../components/Common';
import { formatDateTime, formatDuration } from '../utils/formatters';

export function ScanHistoryPage() {
  const [data, setData] = useState({ items: [], page: 0, totalItems: 0, totalPages: 0 });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [page, setPage] = useState(0);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await s3Api.listScans({ page, size: 20 });
      setData(res);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    load();
  }, [load]);

  if (loading && data.items.length === 0) return <LoadingSpinner label="Loading scan history…" />;
  if (error) return <ErrorBanner title="Scan History Error" message={error} onRetry={load} />;

  return (
    <div className="card">
      <div className="card-header">
        <div>
          <h2 className="card-title">Scan History ({data.totalItems})</h2>
          <p className="card-subtitle">Complete persisted log of scans, single-bucket re-scans, and fix verifications</p>
        </div>
        <button className="btn btn-secondary btn-sm" onClick={load}>
          <RefreshCw size={13} /> Refresh
        </button>
      </div>

      {data.items.length === 0 ? (
        <EmptyState
          icon={History}
          title="No scan records yet"
          description="Run an S3 scan from Overview or S3 Security to record scan history."
        />
      ) : (
        <>
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr>
                  <th>Scan ID</th>
                  <th>Service</th>
                  <th>Scan Type</th>
                  <th>Resource</th>
                  <th>Data Source</th>
                  <th>Scan Date</th>
                  <th>Status</th>
                  <th>Buckets</th>
                  <th>Findings</th>
                  <th>Resolved</th>
                  <th>Duration</th>
                </tr>
              </thead>
              <tbody>
                {data.items.map((s) => (
                  <tr key={s.id}>
                    <td className="mono" style={{ fontWeight: 600 }}>{s.scanCode}</td>
                    <td>{s.service}</td>
                    <td>{s.scanType.replace(/_/g, ' ')}</td>
                    <td className="mono">{s.targetBucket || 'All Buckets'}</td>
                    <td><span className="badge badge-neutral">{s.dataSource}</span></td>
                    <td>{formatDateTime(s.startedAt)}</td>
                    <td><StatusBadge status={s.status} /></td>
                    <td>{s.bucketsScanned}</td>
                    <td>{s.findingsDetected}</td>
                    <td>{s.resolvedFindingsCount}</td>
                    <td>{formatDuration(s.durationMs)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <div className="pagination">
            <span>Page {data.page + 1} of {Math.max(1, data.totalPages)} · {data.totalItems} scan(s)</span>
            <div style={{ display: 'flex', gap: 8 }}>
              <button className="btn btn-secondary btn-sm" disabled={page === 0} onClick={() => setPage((p) => p - 1)}>Previous</button>
              <button className="btn btn-secondary btn-sm" disabled={page + 1 >= data.totalPages} onClick={() => setPage((p) => p + 1)}>Next</button>
            </div>
          </div>
        </>
      )}
    </div>
  );
}
