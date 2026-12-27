import React from 'react';
import { ShieldAlert } from 'lucide-react';
import { SeverityBadge, StatusBadge, EmptyState } from './Common';

/**
 * Shared S3-style Security Findings, Recommendation, and Remediation panel
 * used across EC2, IAM, CloudTrail, and CloudWatch module pages.
 */
export function ModuleFindingsPanel({
  moduleName,
  findings,
  emptyTitle,
  emptyDescription,
  onVerifyOrResolve,
  onMarkInProgress,
  actionLabel = 'Verify & Resolve',
}) {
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
            <th>Recommendation &amp; Steps</th>
            <th>Severity</th>
            <th>Status</th>
            <th>Action</th>
          </tr>
        </thead>
        <tbody>
          {findings.map((f) => {
            const resource = f.resourceId || f.instanceId || f.resourceName || f.entityName || f.ruleId || f.findingCode || moduleName;
            const recommendation = f.recommendation || `Review ${moduleName} security configuration and apply least-privilege controls.`;
            return (
              <tr key={f.id || f.findingId || f.findingCode}>
                <td className="mono">{resource}</td>
                <td style={{ fontWeight: 600 }}>{f.title}</td>
                <td style={{ maxWidth: 320 }}>
                  <div style={{ fontSize: 12.5, fontWeight: 600 }}>{recommendation}</div>
                  {f.remediationSteps && (
                    <details style={{ marginTop: 4 }}>
                      <summary style={{ fontSize: 11.5, color: 'var(--deep-orange)', cursor: 'pointer' }}>
                        Remediation steps
                      </summary>
                      <pre style={{ margin: '6px 0 0', whiteSpace: 'pre-wrap', fontSize: 11.5, color: 'var(--text-muted)', fontFamily: 'inherit' }}>
                        {f.remediationSteps}
                      </pre>
                    </details>
                  )}
                </td>
                <td><SeverityBadge severity={f.severity} /></td>
                <td><StatusBadge status={f.status} /></td>
                <td>
                  {f.status !== 'RESOLVED' ? (
                    <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
                      {onMarkInProgress && f.status !== 'IN_PROGRESS' && (
                        <button className="btn btn-secondary btn-sm" onClick={() => onMarkInProgress(f.id)}>
                          In Progress
                        </button>
                      )}
                      <button className="btn btn-primary btn-sm" onClick={() => onVerifyOrResolve(f.id)}>
                        {actionLabel}
                      </button>
                    </div>
                  ) : (
                    <span style={{ fontSize: 12, color: 'var(--text-muted)' }}>Resolved</span>
                  )}
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}
