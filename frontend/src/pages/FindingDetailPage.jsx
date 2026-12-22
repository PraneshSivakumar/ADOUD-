import React, { useEffect, useState, useCallback } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, ShieldCheck, CheckCircle2, AlertTriangle, Wrench, Info } from 'lucide-react';
import { s3Api } from '../api/s3Api';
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
  const [simulating, setSimulating] = useState(false);
  const [verifyResult, setVerifyResult] = useState(null);
  const [error, setError] = useState(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const f = await s3Api.getFinding(findingId);
      setFinding(f);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, [findingId]);

  useEffect(() => {
    load();
  }, [load]);

  const handleVerifyFix = async () => {
    setVerifying(true);
    setVerifyResult(null);
    try {
      const res = await s3Api.verifyFix(findingId);
      setVerifyResult(res);
      setFinding(res.finding);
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

  const handleSimulateDemoFix = async () => {
    setSimulating(true);
    try {
      const msg = await s3Api.simulateDemoFix(findingId);
      showToast(msg, 'success');
    } catch (err) {
      showToast(err.message, 'error');
    } finally {
      setSimulating(false);
    }
  };

  if (loading) return <LoadingSpinner label="Loading finding details…" />;
  if (error) return <ErrorBanner title="Finding Error" message={error} onRetry={load} />;

  const isResolved = finding.status === 'RESOLVED';

  const parsedSteps = (finding.remediationSteps || '')
    .split('\n')
    .map((line) => line.trim())
    .filter(Boolean);

  const consoleSteps = parsedSteps.filter((l) => !l.startsWith('CLI:'));
  const cliStep = parsedSteps.find((l) => l.startsWith('CLI:'));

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
            <span className="mono">{finding.ruleId}</span> · Bucket:{' '}
            <Link to={`/s3/buckets/${encodeURIComponent(finding.bucketName)}`} className="mono" style={{ color: 'var(--deep-orange)', fontWeight: 600 }}>
              {finding.bucketName}
            </Link>{' '}
            · Source: <strong>{finding.dataSource}</strong>
          </p>
        </div>

        <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
          {(demoMode || finding.dataSource === 'DEMO_SIMULATED') && !isResolved && (
            <button
              className="btn btn-secondary"
              onClick={handleSimulateDemoFix}
              disabled={simulating || verifying}
              title="Available strictly in DEMO_SIMULATED mode to test Verify Fix without AWS/LocalStack."
            >
              <Wrench size={14} />
              {simulating ? 'Simulating…' : 'Simulate Manual Fix (Demo)'}
            </button>
          )}
          <button
            className="btn btn-primary"
            onClick={handleVerifyFix}
            disabled={verifying}
          >
            {verifying ? <span className="spinner spinner-sm" /> : <ShieldCheck size={15} />}
            {verifying ? 'Re-scanning & Verifying…' : 'Verify Fix'}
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
            <h3 className="card-title">Step-by-Step Procedure to Resolve</h3>
            <p style={{ margin: '4px 0 10px', fontSize: 12.5, color: 'var(--text-muted)' }}>
              Follow these steps in order in your AWS Console (or LocalStack CLI), then click <strong>Verify Fix</strong> above.
            </p>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
              {consoleSteps.map((step, idx) => (
                <div
                  key={idx}
                  style={{
                    display: 'flex',
                    alignItems: 'flex-start',
                    gap: 10,
                    padding: '10px 12px',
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
