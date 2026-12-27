import React from 'react';
import { Link } from 'react-router-dom';
import { ShieldAlert } from 'lucide-react';
import { ResponsiveContainer, PieChart, Pie, Cell, Tooltip, Legend } from 'recharts';

/**
 * Shared S3-style top alert banner + 2-column Posture Donut Chart and Active Security Checks
 * grid for EC2, IAM, CloudTrail, and CloudWatch module pages.
 */
export function ModuleAlertBanner({ openCount, moduleLabel }) {
  if (!openCount || openCount <= 0) return null;
  return (
    <div className="error-banner" style={{ justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 12 }}>
      <div style={{ display: 'flex', alignItems: 'flex-start', gap: 10 }}>
        <ShieldAlert size={18} style={{ flexShrink: 0, marginTop: 2 }} />
        <div>
          <strong>{openCount} Open {moduleLabel} Security Issue(s) Detected</strong>
          <div style={{ fontSize: 12.5, marginTop: 2 }}>
            Review the step-by-step fix recommendations below or open the centralized Recommendations page.
          </div>
        </div>
      </div>
      <Link to="/recommendations" className="btn btn-primary btn-sm">
        View Recommendations
      </Link>
    </div>
  );
}

export function ModulePostureAndChecks({
  moduleLabel,
  totalResources,
  openFindings,
  checks,
}) {
  const safeResources = Number(totalResources || 0);
  const safeOpen = Number(openFindings || 0);
  const healthy = Math.max(0, safeResources > 0 ? Math.max(0, safeResources - Math.min(safeResources, safeOpen)) : (safeOpen === 0 ? 1 : 0));
  const postureData = [
    { name: 'Healthy', value: healthy, color: '#059669' },
    { name: 'Open Issues', value: safeOpen, color: '#AB3F05' },
  ].filter((d) => d.value > 0);

  return (
    <div className="split-grid" style={{ marginBottom: 16 }}>
      <div className="card">
        <div className="card-header">
          <div>
            <h3 className="card-title">{moduleLabel} Security Posture</h3>
            <p className="card-subtitle">Proportion of healthy checks versus open security findings</p>
          </div>
        </div>
        {postureData.length === 0 ? (
          <div style={{ height: 220, display: 'grid', placeItems: 'center', color: 'var(--text-muted)', fontSize: 13 }}>
            Run a scan to visualize {moduleLabel} posture.
          </div>
        ) : (
          <div style={{ width: '100%', height: 220 }}>
            <ResponsiveContainer>
              <PieChart>
                <Pie data={postureData} dataKey="value" nameKey="name" innerRadius={52} outerRadius={80} paddingAngle={3}>
                  {postureData.map((entry) => (
                    <Cell key={entry.name} fill={entry.color} />
                  ))}
                </Pie>
                <Tooltip />
                <Legend />
              </PieChart>
            </ResponsiveContainer>
          </div>
        )}
      </div>

      <div className="card">
        <div className="card-header">
          <div>
            <h3 className="card-title">Active {moduleLabel} Security Checks</h3>
            <p className="card-subtitle">Rule-based checks evaluated during every scan</p>
          </div>
        </div>
        <div className="detail-kv" style={{ gridTemplateColumns: 'repeat(auto-fit, minmax(190px, 1fr))' }}>
          {checks.map((c) => (
            <div key={c.code} className="kv-box">
              <div className="kv-label mono">{c.code}</div>
              <div style={{ fontWeight: 600, fontSize: 13, marginTop: 4 }}>{c.label}</div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
