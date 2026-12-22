import React from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, AlertCircle, CheckCircle2, Clock } from 'lucide-react';
import { StatusBadge } from './Common';
import { formatDateTime } from '../utils/formatters';

export function ServiceCard({ service, onScan, scanning }) {
  const hasError = service.status === 'DISCONNECTED' || service.status === 'FAILED' || service.status === 'ERROR';
  const hasFindings = service.implemented && (service.openFindingCount || 0) > 0;
  const isHealthy = service.implemented && !hasError && !hasFindings && (service.status === 'CONNECTED' || service.status === 'SIMULATED');

  return (
    <div
      className={`service-card ${service.implemented ? 'active-module' : ''}`}
      style={
        hasError
          ? { borderColor: '#FCA5A5', background: '#FFFDFD' }
          : hasFindings
          ? { borderColor: '#EC9209' }
          : undefined
      }
    >
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 6 }}>
        <StatusBadge status={service.status} />
        <span style={{ fontSize: 11, fontWeight: 700, color: 'var(--text-muted)', textTransform: 'uppercase' }}>
          {service.serviceKey}
        </span>
      </div>

      <h3 className="service-card-name">{service.serviceName}</h3>
      <p className="service-card-desc">{service.description}</p>

      {/* Clear error or health indication */}
      {hasError && (
        <div
          style={{
            background: 'var(--crit-bg)',
            border: '1px solid var(--crit-bd)',
            color: 'var(--crit-fg)',
            borderRadius: 8,
            padding: '8px 10px',
            fontSize: 12,
            display: 'flex',
            gap: 6,
            alignItems: 'flex-start',
          }}
        >
          <AlertCircle size={14} style={{ flexShrink: 0, marginTop: 2 }} />
          <span>
            <strong>Service Error:</strong> Cannot reach S3 endpoint. Check connection settings.
          </span>
        </div>
      )}

      {!hasError && hasFindings && (
        <div
          style={{
            background: 'var(--high-bg)',
            border: '1px solid var(--high-bd)',
            color: 'var(--high-fg)',
            borderRadius: 8,
            padding: '8px 10px',
            fontSize: 12,
            display: 'flex',
            gap: 6,
            alignItems: 'flex-start',
          }}
        >
          <AlertCircle size={14} style={{ flexShrink: 0, marginTop: 2 }} />
          <span>
            <strong>{service.openFindingCount} issue(s) need attention.</strong> Follow step-by-step fixes.
          </span>
        </div>
      )}

      {isHealthy && (
        <div
          style={{
            background: 'var(--ok-bg)',
            border: '1px solid var(--ok-bd)',
            color: 'var(--ok-fg)',
            borderRadius: 8,
            padding: '8px 10px',
            fontSize: 12,
            display: 'flex',
            gap: 6,
            alignItems: 'center',
          }}
        >
          <CheckCircle2 size={14} />
          <span>Service healthy — no open issues.</span>
        </div>
      )}

      {!service.implemented && (
        <div
          style={{
            background: 'var(--bg-subtle)',
            color: 'var(--text-muted)',
            borderRadius: 8,
            padding: '7px 10px',
            fontSize: 11.5,
            display: 'flex',
            gap: 6,
            alignItems: 'center',
          }}
        >
          <Clock size={13} />
          <span>Planned module (not connected yet)</span>
        </div>
      )}

      <div className="service-metrics">
        <div>
          <div style={{ fontSize: 11, color: 'var(--text-muted)' }}>Resources</div>
          <div className="service-metric-val">
            {service.resourceCount === null || service.resourceCount === undefined ? 'N/A' : service.resourceCount}
          </div>
        </div>
        <div>
          <div style={{ fontSize: 11, color: 'var(--text-muted)' }}>Open Issues</div>
          <div className="service-metric-val">
            {service.openFindingCount === null || service.openFindingCount === undefined ? 'N/A' : service.openFindingCount}
          </div>
        </div>
      </div>

      <div style={{ fontSize: 11.5, color: 'var(--text-muted)' }}>
        Last checked: {service.implemented ? formatDateTime(service.lastScanTime) : 'Not connected'}
      </div>

      <div style={{ display: 'flex', gap: 6, marginTop: 4 }}>
        {onScan && service.implemented && (
          <button
            type="button"
            className="btn btn-primary btn-sm"
            disabled={scanning}
            onClick={() => onScan(service.serviceKey)}
          >
            {scanning ? 'Scanning…' : 'Scan'}
          </button>
        )}
        <Link
          to={hasError ? '/settings' : service.route}
          className={`btn btn-sm ${hasError ? 'btn-danger-outline' : 'btn-secondary'}`}
          style={{ flex: 1 }}
        >
          {hasError ? 'Fix Error' : 'View Details'}
          <ArrowRight size={13} />
        </Link>
      </div>
    </div>
  );
}
