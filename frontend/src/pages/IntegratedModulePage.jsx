import React from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeft, ExternalLink } from 'lucide-react';
import { StatusBadge } from '../components/Common';

export function IntegratedModulePage({ serviceName, serviceCode, moduleUrl, statusLabel = 'CONNECTED' }) {
  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 14, height: 'calc(100vh - 130px)' }}>
      <div
        className="card"
        style={{
          padding: '12px 18px',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          flexWrap: 'wrap',
          gap: 10,
        }}
      >
        <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
          <Link to="/" className="btn btn-ghost btn-sm" style={{ paddingLeft: 0 }}>
            <ArrowLeft size={14} /> Overview
          </Link>
          <strong style={{ fontSize: 15 }}>{serviceName}</strong>
          <StatusBadge status={statusLabel} />
          <span className="mono" style={{ fontSize: 11.5, color: 'var(--text-muted)' }}>
            {moduleUrl}
          </span>
        </div>
        <a
          href={moduleUrl}
          target="_blank"
          rel="noreferrer"
          className="btn btn-primary btn-sm"
        >
          Open {serviceCode} Fullscreen <ExternalLink size={13} />
        </a>
      </div>

      <div
        className="card"
        style={{
          padding: 0,
          flex: 1,
          overflow: 'hidden',
          minHeight: 580,
          display: 'flex',
        }}
      >
        <iframe
          src={moduleUrl}
          title={serviceName}
          style={{ width: '100%', height: '100%', border: 'none', flex: 1 }}
        />
      </div>
    </div>
  );
}
