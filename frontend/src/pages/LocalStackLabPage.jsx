import React, { useState } from 'react';
import { Play, RotateCcw, CheckCircle2, AlertTriangle, Server, ShieldAlert } from 'lucide-react';
import { SeverityBadge, StatusBadge } from '../components/Common';

const INITIAL_CONFIG = {
  bpa: false,
  enc: false,
  ver: true,
  log: false,
};

const INITIAL_FINDINGS = [
  { key: 'bpa', title: 'Block Public Access Disabled', severity: 'HIGH', status: 'OPEN' },
  { key: 'enc', title: 'Default Bucket Encryption Not Configured', severity: 'MEDIUM', status: 'OPEN' },
  { key: 'ver', title: 'Bucket Versioning Disabled', severity: 'LOW', status: 'RESOLVED' },
  { key: 'log', title: 'Server Access Logging Disabled', severity: 'LOW', status: 'OPEN' },
];

export function LocalStackLabPage() {
  const [envMode, setEnvMode] = useState('localstack');
  const [config, setConfig] = useState(INITIAL_CONFIG);
  const [findings, setFindings] = useState(INITIAL_FINDINGS);
  const [activeStep, setActiveStep] = useState(0);
  const [scanning, setScanning] = useState(false);
  const [logMessage, setLogMessage] = useState(
    'Toggle a bucket setting on the left, then click Verify Fix on any OPEN finding.'
  );

  const handleEnvSwitch = (mode) => {
    setEnvMode(mode);
    setActiveStep(0);
    if (mode === 'localstack') {
      setLogMessage('Switched to LocalStack (http://localhost:4566) with local test credentials.');
    } else if (mode === 'offline') {
      setLogMessage('Simulated LocalStack offline: ADOUD reports DISCONNECTED instead of faking data.');
    } else {
      setLogMessage('Switched to Real AWS Account (STS GetCallerIdentity + read-only IAM).');
    }
  };

  const handleRunScan = () => {
    if (scanning) return;
    setScanning(true);
    setActiveStep(1);

    if (envMode === 'offline') {
      setTimeout(() => {
        setActiveStep(3);
        setScanning(false);
        setLogMessage(
          'Scan halted at Step 3 (Connection refused: localhost:4566). Existing DB findings preserved.'
        );
      }, 450);
      return;
    }

    let step = 1;
    const timer = setInterval(() => {
      step += 1;
      if (step <= 5) {
        setActiveStep(step);
      } else {
        clearInterval(timer);
        setScanning(false);
        setFindings((prev) =>
          prev.map((f) => ({ ...f, status: config[f.key] ? 'RESOLVED' : 'OPEN' }))
        );
        setLogMessage(
          `Scan completed against ${envMode === 'aws' ? 'AWS S3' : 'LocalStack (localhost:4566)'}.`
        );
      }
    }, 260);
  };

  const handleVerifyFix = (key) => {
    const target = findings.find((f) => f.key === key);
    if (!target) return;

    if (envMode === 'offline') {
      setLogMessage(
        `Verify Fix failed for "${target.title}": LocalStack (4566) unreachable. Finding remains ${target.status}.`
      );
      return;
    }

    if (config[key]) {
      setFindings((prev) =>
        prev.map((f) => (f.key === key ? { ...f, status: 'RESOLVED' } : f))
      );
      setLogMessage(
        `Verified against live ${envMode === 'aws' ? 'AWS' : 'LocalStack'}: "${target.title}" is fixed -> Marked RESOLVED.`
      );
    } else {
      setFindings((prev) =>
        prev.map((f) => (f.key === key ? { ...f, status: 'OPEN' } : f))
      );
      setLogMessage(
        `Re-checked ${envMode === 'aws' ? 'AWS' : 'LocalStack'}: "${target.title}" is STILL misconfigured -> Remains OPEN.`
      );
    }
  };

  const handleReset = () => {
    setConfig(INITIAL_CONFIG);
    setFindings(INITIAL_FINDINGS);
    setActiveStep(0);
    setLogMessage('Reset complete: LocalStack test bucket restored to initial misconfigured state.');
  };

  const openCount = findings.filter((f) => f.status === 'OPEN').length;

  const pipelineSteps = [
    { id: 1, title: '1. React UI', detail: 'POST /api/s3/scan' },
    { id: 2, title: '2. Spring Boot', detail: 'DynamicS3ClientManager' },
    {
      id: 3,
      title: '3. AWS SDK v2',
      detail:
        envMode === 'localstack'
          ? 'http://localhost:4566'
          : envMode === 'offline'
          ? 'TIMEOUT / REFUSED'
          : 's3.ap-south-1.amazonaws.com',
    },
    { id: 4, title: '4. Rule Engine', detail: '6 S3 Security Rules' },
    { id: 5, title: '5. Persistence', detail: 'Supabase / H2 DB' },
  ];

  return (
    <>
      <div className="hero-strip">
        <div>
          <h2>LocalStack Virtual Process &amp; Remediation Lab</h2>
          <p>
            Interactive walkthrough showing how LocalStack connects to ADOUD, handles errors, and verifies fixes.
          </p>
        </div>
        <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
          <button
            type="button"
            className={`btn btn-sm ${envMode === 'localstack' ? 'btn-primary' : 'btn-secondary'}`}
            onClick={() => handleEnvSwitch('localstack')}
          >
            LocalStack (4566)
          </button>
          <button
            type="button"
            className={`btn btn-sm ${envMode === 'offline' ? 'btn-primary' : 'btn-secondary'}`}
            onClick={() => handleEnvSwitch('offline')}
          >
            LocalStack Offline (Error)
          </button>
          <button
            type="button"
            className={`btn btn-sm ${envMode === 'aws' ? 'btn-primary' : 'btn-secondary'}`}
            onClick={() => handleEnvSwitch('aws')}
          >
            Real AWS Account
          </button>
          <button type="button" className="btn btn-primary btn-sm" onClick={handleRunScan} disabled={scanning}>
            <Play size={14} /> {scanning ? 'Running Scan…' : 'Run S3 Security Scan'}
          </button>
        </div>
      </div>

      {envMode === 'offline' ? (
        <div className="error-banner" style={{ marginBottom: 16 }}>
          <AlertTriangle size={18} style={{ flexShrink: 0, marginTop: 2 }} />
          <div>
            <strong>S3 Service: DISCONNECTED (Connection refused: localhost:4566)</strong>
            <div style={{ fontSize: 12.5, marginTop: 4 }}>
              Step-by-Step Fix: 1) Run <code>.\start-adoud.ps1</code> or <code>docker compose up -d localstack</code> ·
              2) Test Connection in Settings · 3) Re-run Scan.
            </div>
          </div>
        </div>
      ) : (
        <div className="card" style={{ marginBottom: 16, display: 'flex', alignItems: 'center', gap: 10 }}>
          <CheckCircle2 size={18} color="#16A34A" />
          <div style={{ fontSize: 13 }}>
            <strong>
              {envMode === 'localstack'
                ? 'LOCALSTACK CONNECTED (http://localhost:4566)'
                : 'REAL AWS ACCOUNT (STS GetCallerIdentity Verified)'}
            </strong>
            <span style={{ color: 'var(--text-muted)', marginLeft: 8 }}>
              {envMode === 'localstack'
                ? 'Credentials: test / test (local only) · Path-style access enabled'
                : 'Region: ap-south-1 · Read-only IAM permissions'}
            </span>
          </div>
        </div>
      )}

      <div className="card" style={{ marginBottom: 16 }}>
        <div className="card-header">
          <div>
            <div className="card-title">1. Live Request Pipeline</div>
            <div className="card-sub">
              {activeStep === 0
                ? 'Click "Run S3 Security Scan" above to watch each layer execute.'
                : envMode === 'offline' && activeStep === 3
                ? 'Halted at Step 3 — Connection refused on localhost:4566'
                : `Executing Step ${activeStep} of 5`}
            </div>
          </div>
        </div>
        <div className="detail-kv" style={{ gridTemplateColumns: 'repeat(auto-fit, minmax(160px, 1fr))' }}>
          {pipelineSteps.map((s) => {
            const isError = envMode === 'offline' && s.id === 3 && activeStep === 3;
            const isDone = activeStep >= s.id && !isError;
            return (
              <div
                key={s.id}
                className="kv-box"
                style={{
                  borderColor: isError ? '#DC2626' : isDone ? '#EC9209' : undefined,
                  borderWidth: isError || isDone ? 2 : 1,
                }}
              >
                <div className="kv-label">{s.title}</div>
                <div className="mono" style={{ fontSize: 12, marginTop: 4 }}>{s.detail}</div>
              </div>
            );
          })}
        </div>
      </div>

      <div className="split-grid">
        <div className="card">
          <div className="card-header">
            <div>
              <div className="card-title">2. LocalStack Bucket Config</div>
              <div className="card-sub mono">s3://adoud-public-uploads-test</div>
            </div>
            <button type="button" className="btn btn-secondary btn-sm" onClick={handleReset}>
              <RotateCcw size={13} /> Undo / Reset
            </button>
          </div>
          <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
            {[
              { key: 'bpa', label: 'Block Public Access', desc: 'Restricts public ACLs & bucket policies' },
              { key: 'enc', label: 'Default Encryption (AES256)', desc: 'Encrypts objects at rest' },
              { key: 'ver', label: 'Bucket Versioning', desc: 'Protects against accidental deletes' },
              { key: 'log', label: 'Server Access Logging', desc: 'Audits requests to S3 bucket' },
            ].map((item) => (
              <label
                key={item.key}
                className="kv-box"
                style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', cursor: 'pointer' }}
              >
                <div>
                  <div style={{ fontWeight: 600, fontSize: 13 }}>{item.label}</div>
                  <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>{item.desc}</div>
                </div>
                <input
                  type="checkbox"
                  checked={config[item.key]}
                  onChange={(e) => setConfig((prev) => ({ ...prev, [item.key]: e.target.checked }))}
                  style={{ width: 17, height: 17, accentColor: '#EC9209' }}
                />
              </label>
            ))}
          </div>
        </div>

        <div className="card">
          <div className="card-header">
            <div>
              <div className="card-title">3. Findings &amp; Verify Fix</div>
              <div className="card-sub">{openCount} OPEN · {findings.length - openCount} RESOLVED</div>
            </div>
            <ShieldAlert size={18} color="#AB3F05" />
          </div>

          <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
            {findings.map((f) => (
              <div
                key={f.key}
                className="kv-box"
                style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 10 }}
              >
                <div>
                  <div style={{ fontWeight: 600, fontSize: 13 }}>{f.title}</div>
                  <div style={{ display: 'flex', gap: 8, marginTop: 6 }}>
                    <StatusBadge status={f.status} />
                    <SeverityBadge severity={f.severity} />
                  </div>
                </div>
                {f.status === 'OPEN' ? (
                  <button
                    type="button"
                    className="btn btn-primary btn-sm"
                    onClick={() => handleVerifyFix(f.key)}
                  >
                    Verify Fix
                  </button>
                ) : (
                  <span style={{ fontSize: 12, fontWeight: 600, color: '#16A34A' }}>Verified</span>
                )}
              </div>
            ))}
          </div>

          <div
            className="kv-box mono"
            style={{ marginTop: 12, fontSize: 12, color: 'var(--text-muted)', background: 'var(--bg-soft)' }}
          >
            {logMessage}
          </div>
        </div>
      </div>

      <div className="card" style={{ marginTop: 16 }}>
        <div className="card-header">
          <div>
            <div className="card-title">4. Error vs. Misconfiguration Handling</div>
            <div className="card-sub">Why LocalStack connection errors never produce false security findings</div>
          </div>
          <Server size={18} color="#887262" />
        </div>
        <div className="detail-kv">
          <div className="kv-box">
            <div className="kv-label">LocalStack Unreachable</div>
            <div style={{ fontSize: 12.5, marginTop: 4 }}>
              Catches <code>SdkClientException</code>, marks S3 <strong>DISCONNECTED</strong>, and shows the Step-by-Step Fix banner.
            </div>
          </div>
          <div className="kv-box">
            <div className="kv-label">Unsupported API</div>
            <div style={{ fontSize: 12.5, marginTop: 4 }}>
              Tagged as <strong>UNSUPPORTED</strong> or <strong>ERROR</strong> — never claims encryption or logging is missing due to a failed call.
            </div>
          </div>
          <div className="kv-box">
            <div className="kv-label">Verify Fix Flow</div>
            <div style={{ fontSize: 12.5, marginTop: 4 }}>
              Re-queries LocalStack live and only marks a finding <strong>RESOLVED</strong> once the rule passes.
            </div>
          </div>
        </div>
      </div>
    </>
  );
}
