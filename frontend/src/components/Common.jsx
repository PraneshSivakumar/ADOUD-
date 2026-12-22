import React from 'react';
import { humanizeLabel } from '../utils/formatters';

export function SeverityBadge({ severity }) {
  const s = (severity || '').toUpperCase();
  const cls =
    s === 'CRITICAL'
      ? 'badge-critical'
      : s === 'HIGH'
      ? 'badge-high'
      : s === 'MEDIUM'
      ? 'badge-medium'
      : s === 'LOW'
      ? 'badge-low'
      : 'badge-info';

  return <span className={`badge ${cls}`}>{humanizeLabel(s || 'Info')}</span>;
}

export function StatusBadge({ status }) {
  const s = (status || '').toUpperCase();
  let cls = 'badge-neutral';
  if (
    ['SECURE', 'RESOLVED', 'ENABLED', 'BLOCKED', 'COMPLETED', 'CONNECTED', 'AVAILABLE', 'DISABLED_BY_OWNERSHIP'].includes(s)
  ) {
    cls = 'badge-success';
  } else if (['POTENTIALLY_PUBLIC', 'FAILED', 'DISCONNECTED', 'AT_RISK'].includes(s)) {
    cls = 'badge-critical';
  } else if (['OPEN', 'NOT_FULLY_BLOCKED', 'PARTIAL', 'SUSPENDED', 'NOT_CONFIGURED'].includes(s)) {
    cls = 'badge-high';
  } else if (['NEEDS_REVIEW', 'DEMO_SIMULATED', 'DEMO_READY', 'ACCESS_DENIED', 'UNSUPPORTED', 'ERROR'].includes(s)) {
    cls = 'badge-medium';
  } else if (['NOT_CONNECTED', 'NOT_TESTED', 'UNKNOWN'].includes(s)) {
    cls = 'badge-neutral';
  }

  return <span className={`badge ${cls}`}>{humanizeLabel(s || 'Unknown')}</span>;
}

export function StatCard({ label, value, meta, icon: Icon, accent = false, unavailable = false }) {
  return (
    <div className={`kpi-card ${accent ? 'accent' : ''}`}>
      <div className="kpi-top">
        <span className="kpi-label">{label}</span>
        {Icon && (
          <span className="kpi-icon">
            <Icon size={16} />
          </span>
        )}
      </div>
      <div className={`kpi-value ${unavailable ? 'muted' : ''}`}>
        {unavailable ? 'Not Connected' : value ?? 0}
      </div>
      {meta && <div className="kpi-meta">{meta}</div>}
    </div>
  );
}

export function LoadingSpinner({ label = 'Loading data…' }) {
  return (
    <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 10, padding: '44px 16px', color: 'var(--text-secondary)' }}>
      <div className="spinner" />
      <span>{label}</span>
    </div>
  );
}

export function ErrorBanner({ title = 'Unable to load data', message, onRetry }) {
  return (
    <div className="error-banner" role="alert">
      <div>
        <strong style={{ display: 'block', marginBottom: 2 }}>{title}</strong>
        <span style={{ fontSize: 12.5 }}>{message}</span>
      </div>
      {onRetry && (
        <button className="btn btn-danger-outline btn-sm" onClick={onRetry}>
          Retry
        </button>
      )}
    </div>
  );
}

export function EmptyState({ icon: Icon, title, description, action }) {
  return (
    <div className="empty-state">
      {Icon && (
        <div
          style={{
            width: 48,
            height: 48,
            borderRadius: 12,
            background: 'var(--bg-subtle)',
            color: 'var(--deep-orange)',
            display: 'grid',
            placeItems: 'center',
            margin: '0 auto',
          }}
        >
          <Icon size={22} />
        </div>
      )}
      <h3>{title}</h3>
      <p>{description}</p>
      {action}
    </div>
  );
}

export function Toast({ toast, onClose }) {
  if (!toast) return null;
  return (
    <div className={`toast ${toast.type || 'info'}`} role="status">
      <span style={{ flex: 1 }}>{toast.message}</span>
      <button
        onClick={onClose}
        style={{ background: 'transparent', border: 'none', color: '#D1C5B8', cursor: 'pointer', fontWeight: 700 }}
      >
        ×
      </button>
    </div>
  );
}
