import React from 'react';
import { Link } from 'react-router-dom';
import { PlugZap, ArrowLeft } from 'lucide-react';
import { StatusBadge } from '../components/Common';

export function ServicePlaceholderPage({ serviceName, serviceCode, description, plannedCapabilities = [] }) {
  return (
    <div className="card">
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: 10, marginBottom: 18 }}>
        <div>
          <Link to="/" className="btn btn-ghost btn-sm" style={{ paddingLeft: 0, marginBottom: 4 }}>
            <ArrowLeft size={14} /> Back to Dashboard Overview
          </Link>
          <h2 style={{ margin: 0, fontSize: 20 }}>{serviceName}</h2>
        </div>
        <StatusBadge status="NOT_CONNECTED" />
      </div>

      <div className="info-banner" style={{ marginBottom: 18 }}>
        <PlugZap size={18} style={{ flexShrink: 0, marginTop: 2 }} />
        <div>
          <strong>Module Not Yet Implemented — No Fabricated Data Shown</strong>
          <div style={{ fontSize: 12.5, marginTop: 2 }}>
            ADOUD only reports real data from implemented modules. The <strong>{serviceName}</strong> ({serviceCode}) backend
            scanner is reserved as an integration point for future development. It feeds into the shared{' '}
            <code className="mono">security_findings</code> table and centralized dashboard APIs automatically once connected.
          </div>
        </div>
      </div>

      <p style={{ color: 'var(--text-secondary)', marginBottom: 16 }}>{description}</p>

      <h3 className="card-title" style={{ marginBottom: 10 }}>Planned Integration Capabilities</h3>
      <ul style={{ margin: 0, paddingLeft: 20, color: 'var(--text-secondary)', lineHeight: 1.9 }}>
        {plannedCapabilities.map((item) => (
          <li key={item}>{item}</li>
        ))}
      </ul>
    </div>
  );
}
