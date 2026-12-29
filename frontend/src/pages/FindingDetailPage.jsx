import React, { useEffect, useState, useCallback } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, ShieldCheck, CheckCircle2, AlertTriangle, Info } from 'lucide-react';
import { s3Api } from '../api/s3Api';
import { dashboardApi } from '../api/dashboardApi';
import {
  SeverityBadge,
  StatusBadge,
  LoadingSpinner,
  ErrorBanner,
} from '../components/Common';
import { formatDateTime } from '../utils/formatters';

export function FindingDetailPage({ showToast, demoMode }) {
  const { findingId } = useParams();
  const [finding, setFinding] = useState(null);
  const [loading, setLoading] = useState(true);
  const [verifying, setVerifying] = useState(false);
  const [verifyResult, setVerifyResult] = useState(null);
  const [checkedSteps, setCheckedSteps] = useState({});
  const [stepWarning, setStepWarning] = useState(null);
  const [error, setError] = useState(null);

  const isS3Numeric = /^\d+$/.test(String(findingId || ''));

  const normalizeUnified = (u) => {
    if (!u) return null;
    if (u.findingCode && u.bucketName !== undefined) return u;
    return {
      ...u,
      findingCode: u.findingId,
      ruleId: u.moduleName,
      bucketName: u.resourceName || u.resourceId || u.moduleName,
      dataSource: u.moduleName,
      description: u.description || u.title,
      riskExplanation: u.recommendation || `Security issue detected by ${u.moduleName} auditor.`,
      evidence: `Module: ${u.moduleName} | Resource: ${u.resourceId || u.resourceName || 'N/A'} | Status: ${u.status}`,
      severityRuleBasis: `Assigned severity ${u.severity} by ADOUD ${u.moduleName} security rules.`,
    };
  };

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const f = isS3Numeric
        ? await s3Api.getFinding(findingId)
        : normalizeUnified(await dashboardApi.getUnifiedFinding(findingId));
      setFinding(f);
      setCheckedSteps({});
      setStepWarning(null);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, [findingId, isS3Numeric]);

  useEffect(() => {
    load();
  }, [load]);

  const parsedSteps = (finding?.remediationSteps || '')
    .split('\n')
    .map((line) => line.trim())
    .filter(Boolean);

  const consoleSteps = parsedSteps.filter((l) => !l.startsWith('CLI:'));
  const cliStep = parsedSteps.find((l) => l.startsWith('CLI:'));
  const completedStepCount = consoleSteps.filter((_, idx) => Boolean(checkedSteps[idx])).length;
  const allStepsCompleted =
    consoleSteps.length === 0 || completedStepCount === consoleSteps.length;

  const handleVerifyFix = async () => {
    if (finding?.status === 'RESOLVED') {
      if (showToast) showToast('This finding is already RESOLVED.', 'info');
      return;
    }
    if (!allStepsCompleted) {
      const msg = `Complete and check off all ${consoleSteps.length} remediation steps below before verifying (${completedStepCount}/${consoleSteps.length} done).`;
      setStepWarning(msg);
      if (showToast) showToast(msg, 'error');
      return;
    }
    setStepWarning(null);
    setVerifying(true);
    setVerifyResult(null);
    try {
      const res = isS3Numeric
        ? await s3Api.verifyFix(findingId)
        : await dashboardApi.verifyUnifiedFinding(findingId);
      setVerifyResult(res);
      setFinding(isS3Numeric ? res.finding : normalizeUnified(res.finding));
      if (res.verifiedResolved) {
        showToast('Fix verified! Finding status updated to RESOLVED.', 'success');
      } else {
        showToast(res.reason, 'error');
      }
    } catch (err) {
      showToast(err.message, 'error');
    } finally {
      setVerifying(false);
    }
  };

  if (loading) return <LoadingSpinner label="Loading finding details…" />;
  if (error) return <ErrorBanner title="Finding Error" message={error} onRetry={load} />;

  const isResolved = finding.status === 'RESOLVED';

  return (
    <>
      <div style={{ display: 'flex', alignItems: 'flex-start', justifyContent: 'space-between', flexWrap: 'wrap', gap: 14 }}>
        <div>
          <Link to="/findings" className="btn btn-ghost btn-sm" style={{ paddingLeft: 0, marginBottom: 4 }}>
            <ArrowLeft size={14} /> Back to Findings
          </Link>
          <div style={{ display: 'flex', alignItems: 'center', gap: 10, flexWrap: 'wrap' }}>
            <h2 style={{ margin: 0, fontSize: 20 }}>{finding.title}</h2>
            <SeverityBadge severity={finding.severity} />
            <StatusBadge status={finding.status} />
          </div>
          <p style={{ margin: '6px 0 0', fontSize: 12.5, color: 'var(--text-muted)' }}>
            Finding ID: <span className="mono">{finding.findingCode}</span> · Rule:{' '}
            <span className="mono">{finding.ruleId}</span> · Resource:{' '}
            {isS3Numeric ? (
              <Link to={`/s3/buckets/${encodeURIComponent(finding.bucketName)}`} className="mono" style={{ color: 'var(--deep-orange)', fontWeight: 600 }}>
                {finding.bucketName}
              </Link>
            ) : (
              <span className="mono" style={{ color: 'var(--deep-orange)', fontWeight: 600 }}>
                {finding.bucketName}
              </span>
            )}{' '}
            · Source: <strong>{finding.dataSource}</strong>
          </p>
        </div>

        <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
          <button
            className="btn btn-primary"
            onClick={handleVerifyFix}
            disabled={verifying || isResolved}
            title={!allStepsCompleted && !isResolved ? 'Complete all remediation steps below first' : undefined}
          >
            {verifying ? <span className="spinner spinner-sm" /> : <ShieldCheck size={15} />}
            {isResolved ? 'Already Resolved' : verifying ? 'Re-scanning & Verifying…' : 'Verify Fix'}
          </button>
        </div>
      </div>

      {/* Remediation workflow indicator */}
      <div className="workflow-steps">
        <span className="wf-step done">1. Detect</span>
        <span className="wf-step done">2. Explain</span>
        <span className="wf-step done">3. Recommend</span>
        <span className={`wf-step ${isResolved ? 'done' : 'active'}`}>4. Admin Fixes Manually</span>
        <span className={`wf-step ${isResolved ? 'done' : 'active'}`}>5. Re-scan</span>
        <span className={`wf-step ${isResolved ? 'done' : ''}`}>6. Verify</span>
        <span className={`wf-step ${isResolved ? 'done' : ''}`}>7. Resolve</span>
      </div>

      {stepWarning && (
        <div className="error-banner">
          <AlertTriangle size={18} style={{ flexShrink: 0, marginTop: 2 }} />
          <div>
            <strong>Complete Remediation Steps First</strong>
            <div style={{ fontSize: 12.5, marginTop: 2 }}>{stepWarning}</div>
          </div>
        </div>
      )}

      {verifyResult && (
        <div
          className={verifyResult.verifiedResolved ? 'info-banner' : 'error-banner'}
          style={verifyResult.verifiedResolved ? { background: 'var(--ok-bg)', borderColor: 'var(--ok-bd)', color: 'var(--ok-fg)' } : undefined}
        >
          <div style={{ display: 'flex', gap: 10, alignItems: 'flex-start' }}>
            {verifyResult.verifiedResolved ? <CheckCircle2 size={18} /> : <AlertTriangle size={18} />}
            <div>
              <strong>
                {verifyResult.verifiedResolved
                  ? 'Verification Passed — Finding Marked RESOLVED'
                  : 'Verification Result — Finding Remains OPEN'}
              </strong>
              <div style={{ fontSize: 12.5, marginTop: 2 }}>{verifyResult.reason}</div>
              <div style={{ fontSize: 11.5, marginTop: 4, opacity: 0.85 }}>
                Verified at: {formatDateTime(verifyResult.verifiedAt)} · Previous: {verifyResult.previousStatus} → Current: {verifyResult.currentStatus}
              </div>
            </div>
          </div>
        </div>
      )}

      <div className="two-col">
        <div className="card" style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
          <div>
            <h3 className="card-title">What Is Wrong?</h3>
            <p style={{ margin: '6px 0 0', color: 'var(--text-secondary)' }}>{finding.description}</p>
          </div>
          <div>
            <h3 className="card-title">Why Does It Matter?</h3>
            <p style={{ margin: '6px 0 0', color: 'var(--text-secondary)' }}>{finding.riskExplanation}</p>
          </div>
          <div>
            <h3 className="card-title">Evidence Collected</h3>
            <pre className="code-block" style={{ marginTop: 6 }}>{finding.evidence}</pre>
          </div>
          <div>
            <h3 className="card-title">Severity Rule Basis</h3>
            <p style={{ margin: '6px 0 0', color: 'var(--text-secondary)', fontSize: 13 }}>{finding.severityRuleBasis}</p>
          </div>
        </div>

        <div className="card" style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
          <div>
            <h3 className="card-title">Recommendation</h3>
            <p style={{ margin: '6px 0 0', color: 'var(--text-secondary)' }}>{finding.recommendation}</p>
          </div>
          <div>
            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 10 }}>
              <h3 className="card-title">Step-by-Step Procedure to Resolve</h3>
              {!isResolved && consoleSteps.length > 0 && (
                <span className="mono" style={{ fontSize: 12, fontWeight: 700, color: allStepsCompleted ? '#059669' : '#AB3F05' }}>
                  {completedStepCount} / {consoleSteps.length} steps cleared
                </span>
              )}
            </div>
            <p style={{ margin: '4px 0 10px', fontSize: 12.5, color: 'var(--text-muted)' }}>
              Follow and check off each step in order in your AWS Console (or LocalStack CLI), then click <strong>Verify Fix</strong> above.
            </p>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
              {consoleSteps.map((step, idx) => {
                const isDone = isResolved || Boolean(checkedSteps[idx]);
                return (
                  <label
                    key={idx}
                    style={{
                      display: 'flex',
                      alignItems: 'flex-start',
                      gap: 10,
                      padding: '10px 12px',
                      background: isDone ? 'var(--ok-bg)' : 'var(--bg-page)',
                      border: `1px solid ${isDone ? 'var(--ok-bd)' : 'var(--border)'}`,
                      borderRadius: 8,
                      cursor: isResolved ? 'default' : 'pointer',
                    }}
                  >
                    <input
                      type="checkbox"
                      checked={isDone}
                      disabled={isResolved}
                      onChange={(e) => {
                        setStepWarning(null);
                        setCheckedSteps((prev) => ({ ...prev, [idx]: e.target.checked }));
                      }}
                      style={{ marginTop: 3, width: 16, height: 16, accentColor: '#EC9209', flexShrink: 0 }}
                    />
                    <span
                      style={{
                        width: 22,
                        height: 22,
                        borderRadius: '50%',
                        background: isDone ? '#059669' : 'var(--brand-gradient)',
                        color: isDone ? '#FFFFFF' : '#161311',
                        fontWeight: 800,
                        fontSize: 11.5,
                        display: 'grid',
                        placeItems: 'center',
                        flexShrink: 0,
                      }}
                    >
                      {idx + 1}
                    </span>
                    <span style={{ fontSize: 13, color: 'var(--text-primary)', textDecoration: isDone && !isResolved ? 'line-through' : 'none' }}>
                      {step.replace(/^\d+\.\s*/, '')}
                    </span>
                  </label>
                );
              })}
              <div
                style={{
                  display: 'flex',
                  alignItems: 'flex-start',
                  gap: 10,
                  padding: '10px 12px',
                  background: isResolved ? 'var(--ok-bg)' : 'var(--high-bg)',
                  border: `1px solid ${isResolved ? 'var(--ok-bd)' : 'var(--high-bd)'}`,
                  borderRadius: 8,
                }}
              >
                <span
                  style={{
                    width: 22,
                    height: 22,
                    borderRadius: '50%',
                    background: isResolved ? '#059669' : '#AB3F05',
                    color: '#FFFFFF',
                    fontWeight: 800,
                    fontSize: 11.5,
                    display: 'grid',
                    placeItems: 'center',
                    flexShrink: 0,
                  }}
                >
                  {consoleSteps.length + 1}
                </span>
                <span style={{ fontSize: 13, fontWeight: 600 }}>
                  Click <strong>&ldquo;Verify Fix&rdquo;</strong> at the top right so ADOUD re-checks S3 and marks this issue Resolved.
                </span>
              </div>
            </div>

            {cliStep && (
              <details style={{ marginTop: 12 }}>
                <summary style={{ cursor: 'pointer', fontSize: 12.5, fontWeight: 600, color: 'var(--deep-orange)' }}>
                  Optional: AWS CLI Command
                </summary>
                <pre className="code-block" style={{ marginTop: 8 }}>{cliStep.replace(/^CLI:\s*/, '')}</pre>
              </details>
            )}

            <div className="info-banner" style={{ marginTop: 12 }}>
              <Info size={15} style={{ flexShrink: 0, marginTop: 2 }} />
              <span style={{ fontSize: 12 }}>
                ADOUD never changes your cloud settings automatically — you stay in full control.
              </span>
            </div>
          </div>
          <div>
            <h3 className="card-title">How Verification Works</h3>
            <p style={{ margin: '6px 0 0', color: 'var(--text-secondary)', fontSize: 13 }}>{finding.verificationGuidance}</p>
          </div>
          <div className="detail-kv">
            <div className="kv-box"><div className="kv-label">Detected At</div><div className="kv-val">{formatDateTime(finding.detectedAt)}</div></div>
            <div className="kv-box"><div className="kv-label">Last Verified At</div><div className="kv-val">{formatDateTime(finding.lastVerifiedAt)}</div></div>
            <div className="kv-box"><div className="kv-label">Resolved At</div><div className="kv-val">{finding.resolvedAt ? formatDateTime(finding.resolvedAt) : 'Not resolved'}</div></div>
            <div className="kv-box"><div className="kv-label">Last Verification Note</div><div className="kv-val" style={{ fontWeight: 400, fontSize: 12.5 }}>{finding.lastVerificationNote || '—'}</div></div>
          </div>
        </div>
      </div>
    </>
  );
}
