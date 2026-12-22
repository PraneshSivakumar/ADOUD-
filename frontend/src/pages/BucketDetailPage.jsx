import React, { useEffect, useState, useCallback } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, RefreshCw, Info, ShieldAlert } from 'lucide-react';
import { s3Api } from '../api/s3Api';
import {
  StatusBadge,
  SeverityBadge,
  LoadingSpinner,
  ErrorBanner,
  EmptyState,
} from '../components/Common';
import { formatDateTime, formatDuration, prettyJson } from '../utils/formatters';

const TABS = [
  'Overview',
  'Permissions',
  'Public Access',
  'Bucket Policy',
  'ACL',
  'Encryption',
  'Versioning',
  'Logging',
  'Security Findings',
  'Scan History',
];

export function BucketDetailPage({ showToast }) {
  const { bucketName } = useParams();
  const [detail, setDetail] = useState(null);
  const [activeTab, setActiveTab] = useState('Overview');
  const [loading, setLoading] = useState(true);
  const [scanning, setScanning] = useState(false);
  const [error, setError] = useState(null);

  const loadDetail = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await s3Api.getBucketDetail(bucketName);
      setDetail(data);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, [bucketName]);

  useEffect(() => {
    loadDetail();
  }, [loadDetail]);

  const handleRescan = async () => {
    setScanning(true);
    try {
      const res = await s3Api.scanBucket(bucketName);
      showToast(`Re-scanned '${bucketName}': ${res.findingsDetected} open finding(s).`, 'success');
      await loadDetail();
    } catch (err) {
      showToast(err.message, 'error');
    } finally {
      setScanning(false);
    }
  };

  if (loading) return <LoadingSpinner label={`Inspecting bucket ${bucketName}…`} />;
  if (error) return <ErrorBanner title="Bucket Detail Error" message={error} onRetry={loadDetail} />;

  let parsedAcl = null;
  if (detail.aclSummaryJson) {
    try {
      parsedAcl = JSON.parse(detail.aclSummaryJson);
    } catch {
      parsedAcl = null;
    }
  }

  return (
    <>
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: 12 }}>
        <div>
          <Link to="/s3" className="btn btn-ghost btn-sm" style={{ paddingLeft: 0, marginBottom: 4 }}>
            <ArrowLeft size={14} /> Back to S3 Buckets
          </Link>
          <div style={{ display: 'flex', alignItems: 'center', gap: 10, flexWrap: 'wrap' }}>
            <h2 className="mono" style={{ margin: 0, fontSize: 20 }}>{detail.bucketName}</h2>
            <StatusBadge status={detail.securityStatus} />
            <span className="badge badge-neutral">{detail.dataSource}</span>
          </div>
          <p style={{ margin: '4px 0 0', fontSize: 12.5, color: 'var(--text-muted)' }}>
            Region: {detail.region} · Risk Score: {detail.riskScore}/100 · Last scanned: {formatDateTime(detail.lastScannedAt)}
          </p>
        </div>

        <button className="btn btn-primary" onClick={handleRescan} disabled={scanning}>
          {scanning ? <span className="spinner spinner-sm" /> : <RefreshCw size={14} />}
          {scanning ? 'Re-scanning…' : 'Re-scan Bucket'}
        </button>
      </div>

      <div className="card">
        <div className="tabs" role="tablist">
          {TABS.map((tab) => (
            <button
              key={tab}
              role="tab"
              aria-selected={activeTab === tab}
              className={`tab-btn ${activeTab === tab ? 'active' : ''}`}
              onClick={() => setActiveTab(tab)}
            >
              {tab}
              {tab === 'Security Findings' && detail.openFindingsCount > 0 && ` (${detail.openFindingsCount})`}
            </button>
          ))}
        </div>

        {activeTab === 'Overview' && (
          <div className="detail-kv">
            <div className="kv-box"><div className="kv-label">Bucket Name</div><div className="kv-val mono">{detail.bucketName}</div></div>
            <div className="kv-box"><div className="kv-label">Region</div><div className="kv-val">{detail.region || 'Unknown'}</div></div>
            <div className="kv-box"><div className="kv-label">Creation Date</div><div className="kv-val">{formatDateTime(detail.creationDate)}</div></div>
            <div className="kv-box"><div className="kv-label">Security Status</div><div className="kv-val"><StatusBadge status={detail.securityStatus} /> (Risk: {detail.riskScore}/100)</div></div>
            <div className="kv-box"><div className="kv-label">Public Access</div><div className="kv-val"><StatusBadge status={detail.publicAccessStatus} /></div></div>
            <div className="kv-box"><div className="kv-label">Encryption</div><div className="kv-val"><StatusBadge status={detail.encryptionStatus} /> {detail.encryptionType || ''}</div></div>
            <div className="kv-box"><div className="kv-label">Versioning</div><div className="kv-val"><StatusBadge status={detail.versioningStatus} /></div></div>
            <div className="kv-box"><div className="kv-label">Logging</div><div className="kv-val"><StatusBadge status={detail.loggingStatus} /></div></div>
          </div>
        )}

        {activeTab === 'Permissions' && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
            <div className="info-banner">
              <Info size={16} style={{ flexShrink: 0, marginTop: 2 }} />
              <span>
                Effective S3 access depends on the combination of <strong>account-level Block Public Access</strong>,{' '}
                <strong>bucket-level Block Public Access</strong>, <strong>bucket policy</strong>, <strong>ACL</strong>, and{' '}
                <strong>IAM identity policies</strong>.
              </span>
            </div>
            <div className="detail-kv">
              <div className="kv-box"><div className="kv-label">Object Ownership Controls</div><div className="kv-val">{detail.ownershipControls || 'Unknown'}</div></div>
              <div className="kv-box"><div className="kv-label">Public Access Summary</div><div className="kv-val"><StatusBadge status={detail.publicAccessStatus} /></div></div>
              <div className="kv-box"><div className="kv-label">Bucket Policy State</div><div className="kv-val"><StatusBadge status={detail.policyState} /></div></div>
              <div className="kv-box"><div className="kv-label">ACL Inspection State</div><div className="kv-val"><StatusBadge status={detail.aclState} /></div></div>
            </div>
          </div>
        )}

        {activeTab === 'Public Access' && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
            <div className="info-banner">
              <Info size={16} style={{ flexShrink: 0, marginTop: 2 }} />
              <span>
                API inspection state: <strong>{detail.pabState}</strong>. Note: AWS account-level Block Public Access
                settings (which require account-level read permissions) and bucket policies also govern effective public exposure.
              </span>
            </div>
            <div className="detail-kv">
              <div className="kv-box"><div className="kv-label">BlockPublicAcls</div><div className="kv-val">{String(detail.blockPublicAcls ?? 'Not Configured / Unavailable')}</div></div>
              <div className="kv-box"><div className="kv-label">IgnorePublicAcls</div><div className="kv-val">{String(detail.ignorePublicAcls ?? 'Not Configured / Unavailable')}</div></div>
              <div className="kv-box"><div className="kv-label">BlockPublicPolicy</div><div className="kv-val">{String(detail.blockPublicPolicy ?? 'Not Configured / Unavailable')}</div></div>
              <div className="kv-box"><div className="kv-label">RestrictPublicBuckets</div><div className="kv-val">{String(detail.restrictPublicBuckets ?? 'Not Configured / Unavailable')}</div></div>
            </div>
          </div>
        )}

        {activeTab === 'Bucket Policy' && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
            <div>Policy API State: <StatusBadge status={detail.policyState} /></div>
            {detail.policyJson ? (
              <pre className="code-block">{prettyJson(detail.policyJson)}</pre>
            ) : (
              <EmptyState
                icon={Info}
                title="No bucket policy attached or available"
                description={`Policy state returned: ${detail.policyState}. ADOUD evaluates Deny statements separately from Allow statements to avoid false positives.`}
              />
            )}
          </div>
        )}

        {activeTab === 'ACL' && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
            <div style={{ display: 'flex', gap: 10, alignItems: 'center' }}>
              <span>ACL State: <StatusBadge status={detail.aclState} /></span>
              <span>Ownership: <strong>{detail.ownershipControls || 'Unknown'}</strong></span>
            </div>
            {parsedAcl?.grants?.length > 0 ? (
              <div className="table-wrap">
                <table className="table">
                  <thead>
                    <tr>
                      <th>Grantee Type</th>
                      <th>Grantee Identifier / URI</th>
                      <th>Permission</th>
                    </tr>
                  </thead>
                  <tbody>
                    {parsedAcl.grants.map((g, idx) => (
                      <tr key={idx}>
                        <td>{g.granteeType}</td>
                        <td className="mono">{g.granteeUri || g.displayName || g.granteeId || '—'}</td>
                        <td><strong>{g.permission}</strong></td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            ) : (
              <EmptyState
                icon={Info}
                title={detail.aclState === 'DISABLED_BY_OWNERSHIP' ? 'ACLs Disabled (Recommended)' : 'No ACL grants returned'}
                description={
                  detail.aclState === 'DISABLED_BY_OWNERSHIP'
                    ? 'Object Ownership is set to BucketOwnerEnforced, disabling legacy ACLs.'
                    : `ACL inspection state: ${detail.aclState}.`
                }
              />
            )}
          </div>
        )}

        {activeTab === 'Encryption' && (
          <div className="detail-kv">
            <div className="kv-box"><div className="kv-label">Encryption Status</div><div className="kv-val"><StatusBadge status={detail.encryptionStatus} /></div></div>
            <div className="kv-box"><div className="kv-label">Encryption Algorithm</div><div className="kv-val mono">{detail.encryptionType || 'Not configured / Unavailable'}</div></div>
            <div className="kv-box" style={{ gridColumn: '1 / -1' }}>
              <div className="kv-label">Important Note</div>
              <div className="kv-val" style={{ fontWeight: 400 }}>
                ADOUD never reports encryption as absent if the GetBucketEncryption API call fails with ACCESS_DENIED, ERROR, or UNSUPPORTED.
              </div>
            </div>
          </div>
        )}

        {activeTab === 'Versioning' && (
          <div className="detail-kv">
            <div className="kv-box"><div className="kv-label">Versioning Status</div><div className="kv-val"><StatusBadge status={detail.versioningStatus} /></div></div>
            <div className="kv-box">
              <div className="kv-label">Why Versioning Matters</div>
              <div className="kv-val" style={{ fontWeight: 400 }}>
                Protects against accidental deletion, overwrites, and ransomware by retaining previous object versions.
              </div>
            </div>
          </div>
        )}

        {activeTab === 'Logging' && (
          <div className="detail-kv">
            <div className="kv-box"><div className="kv-label">Logging Status</div><div className="kv-val"><StatusBadge status={detail.loggingStatus} /></div></div>
            <div className="kv-box"><div className="kv-label">Target Bucket</div><div className="kv-val mono">{detail.loggingTargetBucket || '—'}</div></div>
            <div className="kv-box"><div className="kv-label">Target Prefix</div><div className="kv-val mono">{detail.loggingTargetPrefix || '—'}</div></div>
            <div className="kv-box">
              <div className="kv-label">Why Server Access Logging Matters</div>
              <div className="kv-val" style={{ fontWeight: 400 }}>
                Records requester, timestamp, action, and HTTP status for object access to support auditing and incident forensics.
              </div>
            </div>
          </div>
        )}

        {activeTab === 'Security Findings' && (
          detail.findings.length === 0 ? (
            <EmptyState
              icon={ShieldAlert}
              title="No security findings for this bucket"
              description="All evaluated S3 security rules passed for this bucket."
            />
          ) : (
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr>
                    <th>Code</th>
                    <th>Rule</th>
                    <th>Title</th>
                    <th>Severity</th>
                    <th>Status</th>
                    <th>Last Verified</th>
                    <th></th>
                  </tr>
                </thead>
                <tbody>
                  {detail.findings.map((f) => (
                    <tr key={f.id}>
                      <td className="mono">{f.findingCode}</td>
                      <td className="mono">{f.ruleId}</td>
                      <td style={{ fontWeight: 600 }}>{f.title}</td>
                      <td><SeverityBadge severity={f.severity} /></td>
                      <td><StatusBadge status={f.status} /></td>
                      <td>{formatDateTime(f.lastVerifiedAt)}</td>
                      <td>
                        <Link to={`/findings/${f.id}`} className="btn btn-primary btn-sm">
                          Remediate / Verify
                        </Link>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        )}

        {activeTab === 'Scan History' && (
          detail.scanHistory.length === 0 ? (
            <EmptyState icon={Info} title="No bucket-specific scans yet" description="Use 'Re-scan Bucket' to create a bucket scan entry." />
          ) : (
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr>
                    <th>Scan ID</th>
                    <th>Type</th>
                    <th>Status</th>
                    <th>Findings</th>
                    <th>Resolved</th>
                    <th>Started At</th>
                    <th>Duration</th>
                  </tr>
                </thead>
                <tbody>
                  {detail.scanHistory.map((s) => (
                    <tr key={s.id}>
                      <td className="mono">{s.scanCode}</td>
                      <td>{s.scanType.replace(/_/g, ' ')}</td>
                      <td><StatusBadge status={s.status} /></td>
                      <td>{s.findingsDetected}</td>
                      <td>{s.resolvedFindingsCount}</td>
                      <td>{formatDateTime(s.startedAt)}</td>
                      <td>{formatDuration(s.durationMs)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        )}
      </div>
    </>
  );
}
