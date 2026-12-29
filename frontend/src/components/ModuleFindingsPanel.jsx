import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { ShieldAlert, ChevronDown, ChevronUp } from 'lucide-react';
import { SeverityBadge, StatusBadge, EmptyState } from './Common';

/**
 * Shared Security Findings & Step-by-Step Recommendation panel for EC2, IAM, CloudTrail, and CloudWatch.
 * Mirrors S3's numbered "Step-by-Step Procedure to Resolve" without auto-resolving buttons.
 */
export function ModuleFindingsPanel({
  moduleName,
  findings,
  emptyTitle,
  emptyDescription,
}) {
  const [expandedId, setExpandedId] = useState(null);

  if (!findings || findings.length === 0) {
    return <EmptyState icon={ShieldAlert} title={emptyTitle} description={emptyDescription} />;
  }

  return (
    <div className="table-wrap">
      <table className="table">
        <thead>
          <tr>
            <th>Resource</th>
            <th>Issue</th>
            <th>Recommendation &amp; Fix Steps</th>
            <th>Severity</th>
            <th>Status</th>
            <th>Action</th>
          </tr>
        </thead>
        <tbody>
          {findings.map((f) => {
            const key = f.id || f.findingId || f.findingCode || f.title;
            const prefix = moduleName === 'CloudTrail' ? 'CT' : moduleName === 'CloudWatch' ? 'CW' : moduleName.toUpperCase();
            const unifiedId = `${prefix}-${f.findingCode || f.id || f.findingId}`;
            const resource = f.resourceId || f.instanceId || f.resourceName || f.entityName || f.ruleId || f.findingCode || moduleName;
            const recommendation = f.recommendation || `Review ${moduleName} security configuration and apply least-privilege controls.`;
            const steps = (f.remediationSteps || '')
              .split('\n')
              .map((line) => line.trim())
              .filter(Boolean);
            const isOpen = expandedId === key;

            return (
              <React.Fragment key={key}>
                <tr>
                  <td className="mono">{resource}</td>
                  <td style={{ fontWeight: 600 }}>{f.title}</td>
                  <td style={{ maxWidth: 420 }}>
                    <div style={{ fontSize: 12.5, fontWeight: 600 }}>{recommendation}</div>
                    {steps.length > 0 && (
                      <button
                        type="button"
                        className="btn btn-ghost btn-sm"
                        style={{ paddingLeft: 0, marginTop: 4, color: 'var(--deep-orange)', fontSize: 12 }}
                        onClick={() => setExpandedId(isOpen ? null : key)}
                      >
                        {isOpen ? <ChevronUp size={14} /> : <ChevronDown size={14} />}
                        {isOpen ? 'Hide Steps to Resolve' : `View Steps to Resolve (${steps.length})`}
                      </button>
                    )}
                  </td>
                  <td><SeverityBadge severity={f.severity} /></td>
                  <td><StatusBadge status={f.status} /></td>
                  <td>
                    <Link to={`/findings/${encodeURIComponent(unifiedId)}`} className="btn btn-primary btn-sm">
                      View &amp; Verify
                    </Link>
                  </td>
                </tr>
                {isOpen && steps.length > 0 && (
                  <tr>
                    <td colSpan={6} style={{ background: 'var(--bg-soft)', padding: '14px 16px' }}>
                      <div style={{ fontWeight: 700, fontSize: 13, marginBottom: 10 }}>
                        Step-by-Step Procedure to Resolve ({f.title})
                      </div>
                      <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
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
                            <span style={{ fontSize: 13, color: 'var(--text-primary)' }}>
                              {step.replace(/^\d+\.\s*/, '')}
                            </span>
                          </div>
                        ))}
                      </div>
                    </td>
                  </tr>
                )}
              </React.Fragment>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}
