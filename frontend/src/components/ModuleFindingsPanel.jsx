import React from 'react';
import { ShieldAlert } from 'lucide-react';
import { SeverityBadge, StatusBadge, EmptyState } from './Common';

/**
 * Shared Security Findings & Recommendation panel for EC2, IAM, CloudTrail, and CloudWatch.
 * Displays the detected issue and its actionable fix recommendation without auto-resolving.
 */
export function ModuleFindingsPanel({
  moduleName,
  findings,
  emptyTitle,
  emptyDescription,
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
            <th>Recommendation</th>
            <th>Severity</th>
            <th>Status</th>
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
                <td style={{ maxWidth: 360 }}>
                  <div style={{ fontSize: 12.5 }}>{recommendation}</div>
                </td>
                <td><SeverityBadge severity={f.severity} /></td>
                <td><StatusBadge status={f.status} /></td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}
