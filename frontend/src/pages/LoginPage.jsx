import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Shield, KeyRound, Server, Eye, EyeOff, ArrowRight, Info, AlertTriangle } from 'lucide-react';
import { authApi } from '../api/authApi';

const REGIONS = ['us-east-1', 'us-east-2', 'us-west-1', 'us-west-2', 'ap-south-1', 'eu-west-1', 'eu-central-1'];

export function LoginPage({ onLoginSuccess, showToast }) {
  const navigate = useNavigate();
  const [mode, setMode] = useState('localstack'); // 'localstack' | 'aws'
  const [region, setRegion] = useState('us-east-1');
  const [endpointUrl, setEndpointUrl] = useState('http://localhost:4566');
  const [accessKeyId, setAccessKeyId] = useState('');
  const [secretAccessKey, setSecretAccessKey] = useState('');
  const [sessionToken, setSessionToken] = useState('');
  const [showSecret, setShowSecret] = useState(false);

  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState(null);

  const submitLogin = async (verifyConnection = true) => {
    setSubmitting(true);
    setError(null);
    try {
      const res = await authApi.login({
        mode,
        region,
        endpointUrl: mode === 'localstack' ? endpointUrl : null,
        accessKeyId: accessKeyId.trim() || null,
        secretAccessKey: secretAccessKey.trim() || null,
        sessionToken: mode === 'aws' ? sessionToken.trim() || null : null,
        verifyConnection,
      });
      if (onLoginSuccess) onLoginSuccess(res);
      if (showToast) {
        showToast(
          verifyConnection
            ? `Connected to ${res.dataSource} (${res.bucketCount ?? 0} bucket(s) found)`
            : `Prototype session started in ${res.dataSource} mode (unverified)`,
          'success'
        );
      }
      navigate('/');
    } catch (err) {
      setError(err.message);
    } finally {
      setSubmitting(false);
    }
  };

  const handleSubmit = (e) => {
    e.preventDefault();
    submitLogin(true);
  };

  return (
    <div
      style={{
        minHeight: '100vh',
        background: 'radial-gradient(circle at top right, rgba(242,204,124,0.28), transparent 45%), var(--bg-page)',
        display: 'grid',
        placeItems: 'center',
        padding: 20,
      }}
    >
      <div
        className="card"
        style={{
          width: '100%',
          maxWidth: 500,
          padding: 28,
          boxShadow: '0 14px 40px rgba(28, 24, 21, 0.08)',
        }}
      >
        <div style={{ display: 'flex', alignItems: 'center', gap: 12, marginBottom: 20 }}>
          <div className="brand-mark" style={{ width: 42, height: 42, fontSize: 18 }}>
            A
          </div>
          <div>
            <h1 style={{ margin: 0, fontSize: 20, fontWeight: 800, letterSpacing: '0.02em' }}>ADOUD Cloud Sign-In</h1>
            <p style={{ margin: 0, fontSize: 12.5, color: 'var(--text-muted)' }}>
              Connect with your AWS Account or LocalStack Virtual AWS
            </p>
          </div>
        </div>

        {/* Mode Selector Tabs */}
        <div
          style={{
            display: 'grid',
            gridTemplateColumns: '1fr 1fr',
            gap: 8,
            padding: 4,
            background: 'var(--bg-subtle)',
            borderRadius: 10,
            marginBottom: 20,
          }}
        >
          <button
            type="button"
            onClick={() => { setMode('localstack'); setError(null); }}
            className={`btn ${mode === 'localstack' ? 'btn-primary' : 'btn-ghost'}`}
            style={{ justifyContent: 'center' }}
          >
            <Server size={15} /> LocalStack (Virtual AWS)
          </button>
          <button
            type="button"
            onClick={() => { setMode('aws'); setError(null); }}
            className={`btn ${mode === 'aws' ? 'btn-primary' : 'btn-ghost'}`}
            style={{ justifyContent: 'center' }}
          >
            <KeyRound size={15} /> Real AWS Account
          </button>
        </div>

        <form onSubmit={handleSubmit} style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
          {mode === 'localstack' ? (
            <div className="info-banner" style={{ padding: '10px 12px' }}>
              <Info size={16} style={{ flexShrink: 0, marginTop: 2 }} />
              <span style={{ fontSize: 12.5 }}>
                <strong>Don&apos;t have a LocalStack ID?</strong> Leave the Access ID blank — ADOUD automatically
                uses LocalStack&apos;s built-in <code className="mono">test</code> credentials on{' '}
                <code className="mono">http://localhost:4566</code>.
              </span>
            </div>
          ) : (
            <div className="info-banner" style={{ padding: '10px 12px' }}>
              <Shield size={16} style={{ flexShrink: 0, marginTop: 2 }} />
              <span style={{ fontSize: 12.5 }}>
                Use <strong>read-only IAM credentials</strong>. Secret keys stay in server memory only and are never saved to the database.
              </span>
            </div>
          )}

          {mode === 'localstack' && (
            <div>
              <label className="kv-label" style={{ display: 'block', marginBottom: 5 }}>
                LocalStack Endpoint URL
              </label>
              <input
                className="input"
                style={{ width: '100%' }}
                value={endpointUrl}
                onChange={(e) => setEndpointUrl(e.target.value)}
                placeholder="http://localhost:4566"
                required
              />
            </div>
          )}

          <div>
            <label className="kv-label" style={{ display: 'block', marginBottom: 5 }}>
              {mode === 'aws' ? 'AWS Access Key ID *' : 'LocalStack ID / Access Key (Optional)'}
            </label>
            <input
              className="input mono"
              style={{ width: '100%' }}
              value={accessKeyId}
              onChange={(e) => setAccessKeyId(e.target.value)}
              placeholder={mode === 'aws' ? 'AKIAIOSFODNN7EXAMPLE' : 'test (leave blank if you have no ID)'}
              required={mode === 'aws'}
            />
          </div>

          <div>
            <label className="kv-label" style={{ display: 'block', marginBottom: 5 }}>
              {mode === 'aws' ? 'AWS Secret Access Key *' : 'LocalStack Secret Key (Optional)'}
            </label>
            <div style={{ position: 'relative' }}>
              <input
                type={showSecret ? 'text' : 'password'}
                className="input mono"
                style={{ width: '100%', paddingRight: 38 }}
                value={secretAccessKey}
                onChange={(e) => setSecretAccessKey(e.target.value)}
                placeholder={mode === 'aws' ? 'Enter secret access key' : 'test (leave blank for default)'}
                required={mode === 'aws'}
              />
              <button
                type="button"
                onClick={() => setShowSecret((s) => !s)}
                aria-label="Toggle secret visibility"
                style={{
                  position: 'absolute',
                  right: 8,
                  top: '50%',
                  transform: 'translateY(-50%)',
                  background: 'transparent',
                  border: 'none',
                  cursor: 'pointer',
                  color: 'var(--text-muted)',
                }}
              >
                {showSecret ? <EyeOff size={15} /> : <Eye size={15} />}
              </button>
            </div>
          </div>

          {mode === 'aws' && (
            <div>
              <label className="kv-label" style={{ display: 'block', marginBottom: 5 }}>
                AWS Session Token (Optional — for STS)
              </label>
              <input
                className="input mono"
                style={{ width: '100%' }}
                value={sessionToken}
                onChange={(e) => setSessionToken(e.target.value)}
                placeholder="Optional temporary session token"
              />
            </div>
          )}

          <div>
            <label className="kv-label" style={{ display: 'block', marginBottom: 5 }}>
              AWS Region
            </label>
            <select
              className="select"
              style={{ width: '100%' }}
              value={region}
              onChange={(e) => setRegion(e.target.value)}
            >
              {REGIONS.map((r) => (
                <option key={r} value={r}>{r}</option>
              ))}
            </select>
          </div>

          {error && (
            <div className="error-banner" style={{ flexDirection: 'column', gap: 10 }}>
              <div style={{ display: 'flex', gap: 8, alignItems: 'flex-start' }}>
                <AlertTriangle size={16} style={{ flexShrink: 0, marginTop: 2 }} />
                <div style={{ fontSize: 12.5 }}>{error}</div>
              </div>
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                disabled={submitting}
                onClick={() => submitLogin(false)}
              >
                Continue to Prototype Dashboard Anyway (Verify Later)
              </button>
            </div>
          )}

          <button type="submit" className="btn btn-primary" disabled={submitting} style={{ marginTop: 4, padding: '10px 16px' }}>
            {submitting ? <span className="spinner spinner-sm" /> : <ArrowRight size={15} />}
            {submitting
              ? 'Verifying & Signing In…'
              : mode === 'aws'
              ? 'Sign In with AWS Account'
              : 'Sign In with LocalStack'}
          </button>
        </form>
      </div>
    </div>
  );
}
