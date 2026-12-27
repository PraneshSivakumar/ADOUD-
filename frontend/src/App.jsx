import React, { useState, useCallback, useEffect } from 'react';
import { BrowserRouter, Routes, Route, useLocation, useNavigate, Link } from 'react-router-dom';
import { Menu, AlertTriangle, CheckCircle2, AlertCircle } from 'lucide-react';
import { Sidebar } from './components/Sidebar';
import { Toast } from './components/Common';
import { OverviewPage } from './pages/OverviewPage';
import { S3OverviewPage } from './pages/S3OverviewPage';
import { BucketDetailPage } from './pages/BucketDetailPage';
import { FindingsPage } from './pages/FindingsPage';
import { RecommendationsPage } from './pages/RecommendationsPage';
import { FindingDetailPage } from './pages/FindingDetailPage';
import { ScanHistoryPage } from './pages/ScanHistoryPage';
import { ServicePlaceholderPage } from './pages/ServicePlaceholderPage';
import { SettingsPage } from './pages/SettingsPage';
import { LocalStackLabPage } from './pages/LocalStackLabPage';
import { LoginPage } from './pages/LoginPage';
import { Ec2ModulePage } from './pages/Ec2ModulePage';
import { IamModulePage } from './pages/IamModulePage';
import { CloudTrailModulePage } from './pages/CloudTrailModulePage';
import { CloudWatchModulePage } from './pages/CloudWatchModulePage';
import { dashboardApi } from './api/dashboardApi';
import { authApi } from './api/authApi';

const ROUTE_TITLES = {
  '/': { title: 'Dashboard Overview', subtitle: 'Centralized cloud security posture & AWS service telemetry' },
  '/s3': { title: 'Amazon S3 Security Auditor', subtitle: 'Bucket inventory, configuration inspection & rule auditing' },
  '/findings': { title: 'Security Findings', subtitle: 'Detected misconfigurations, evidence & verification status' },
  '/recommendations': { title: 'Security Recommendations', subtitle: 'Centralized fix guidance & step-by-step remediation across all 5 modules' },
  '/scans': { title: 'Scan History', subtitle: 'Audit trail of full scans, re-scans & fix verifications' },
  '/ec2': { title: 'EC2 Monitoring', subtitle: 'EC2 instance & security group auditing (Port 8082)' },
  '/iam': { title: 'IAM Security', subtitle: 'IAM user, role, policy & MFA auditing (Port 8081)' },
  '/cloudtrail': { title: 'CloudTrail Activity', subtitle: 'API trail ingestion & threat detection (Port 8083)' },
  '/cloudwatch': { title: 'CloudWatch Monitoring', subtitle: 'Metrics, logs, alarms & anomaly detection (Port 8084)' },
  '/localstack-lab': { title: 'LocalStack Process Lab', subtitle: 'Interactive LocalStack architecture, error handling & Verify Fix walkthrough' },
  '/settings': { title: 'Settings & Connection', subtitle: 'AWS SDK v2 mode, LocalStack endpoint & audit logs' },
};

function AppLayout() {
  const location = useLocation();
  const navigate = useNavigate();
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [toast, setToast] = useState(null);
  const [meta, setMeta] = useState({ dataSource: null, demoMode: false });
  const [session, setSession] = useState(null);
  const [activeEnv, setActiveEnv] = useState(null);
  const [envKey, setEnvKey] = useState(0);

  const showToast = useCallback((message, type = 'info') => {
    setToast({ message, type });
    setTimeout(() => {
      setToast((curr) => (curr && curr.message === message ? null : curr));
    }, 5000);
  }, []);

  useEffect(() => {
    dashboardApi
      .getConnectionSettings()
      .then((s) => setMeta({ dataSource: s.dataSource, demoMode: s.demoMode }))
      .catch(() => {});
    authApi
      .getSession()
      .then((s) => setSession(s))
      .catch(() => {});
    dashboardApi
      .getActiveEnvironment()
      .then((env) => setActiveEnv(env))
      .catch(() => {});
  }, []);

  const handleSwitchEnvironment = async (newEnvId) => {
    try {
      const updated = await dashboardApi.switchEnvironment(newEnvId);
      setActiveEnv(updated);
      setMeta({ dataSource: updated.environmentType, demoMode: false });
      setEnvKey((k) => k + 1);
      showToast(`Active environment switched to ${updated.environmentName}`, 'success');
    } catch (err) {
      showToast(err.message, 'error');
    }
  };

  const handleLogout = async () => {
    try {
      await authApi.logout();
    } catch {}
    sessionStorage.removeItem('adoud_logged_in');
    setSession(null);
    navigate('/login');
  };

  if (location.pathname === '/login') {
    return (
      <>
        <LoginPage
          showToast={showToast}
          onLoginSuccess={(s) => {
            sessionStorage.setItem('adoud_logged_in', '1');
            setSession(s);
            setMeta({ dataSource: s.dataSource, demoMode: false });
          }}
        />
        <Toast toast={toast} onClose={() => setToast(null)} />
      </>
    );
  }

  const baseInfo =
    ROUTE_TITLES[location.pathname] ||
    (location.pathname.startsWith('/s3/buckets/')
      ? { title: 'S3 Bucket Security Detail', subtitle: '10-tab deep inspection & rule findings' }
      : location.pathname.startsWith('/findings/')
      ? { title: 'Finding Remediation & Verification', subtitle: 'Guided Detect → Recommend → Re-scan → Verify → Resolve' }
      : { title: 'ADOUD Platform', subtitle: 'Cloud Security Monitoring' });

  return (
    <div className="app-shell">
      <Sidebar
        isOpen={sidebarOpen}
        onClose={() => setSidebarOpen(false)}
        dataSource={meta.dataSource}
        session={session}
        onLogout={handleLogout}
      />
      <div className="main-area">
        {meta.demoMode && (
          <div className="demo-banner">
            <AlertTriangle size={15} />
            <span>
              DEMO MODE ACTIVE — Displaying clearly labelled simulated S3 dataset (DEMO_SIMULATED), not live AWS cloud data.
            </span>
          </div>
        )}
        <header className="topbar">
          <div className="topbar-left">
            <button className="mobile-menu-btn" onClick={() => setSidebarOpen((o) => !o)} aria-label="Toggle Menu">
              <Menu size={18} />
            </button>
            <div>
              <h1 className="page-heading">{baseInfo.title}</h1>
              <p className="page-subtitle">{baseInfo.subtitle}</p>
            </div>
          </div>
          <div className="topbar-actions">
            {activeEnv && (
              <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                <span style={{ fontSize: 11, fontWeight: 700, color: 'var(--text-muted)', textTransform: 'uppercase' }}>
                  Active Environment:
                </span>
                <select
                  className="select"
                  style={{ padding: '5px 10px', fontSize: 12.5, fontWeight: 600 }}
                  value={activeEnv.environmentId}
                  onChange={(e) => handleSwitchEnvironment(e.target.value)}
                >
                  <option value="env-localstack">LOCALSTACK (Virtual AWS)</option>
                  <option value="env-aws">AWS ACCOUNT (Real AWS)</option>
                </select>
              </div>
            )}
            {activeEnv && (
              <span
                className={`badge ${
                  activeEnv.connectionStatus === 'CONNECTED'
                    ? 'badge-success'
                    : activeEnv.connectionStatus === 'ERROR'
                    ? 'badge-critical'
                    : 'badge-medium'
                }`}
                title={activeEnv.lastError || `Active environment status: ${activeEnv.connectionStatus}`}
              >
                {activeEnv.connectionStatus === 'CONNECTED' ? (
                  <CheckCircle2 size={12} />
                ) : (
                  <AlertCircle size={12} />
                )}
                {location.pathname.startsWith('/cloudwatch')
                  ? 'CloudWatch: Active'
                  : location.pathname.startsWith('/cloudtrail')
                  ? 'CloudTrail: Active'
                  : location.pathname.startsWith('/iam')
                  ? 'IAM: Active'
                  : location.pathname.startsWith('/ec2')
                  ? 'EC2: Active'
                  : `Env: ${activeEnv.connectionStatus}`}
              </span>
            )}
            {meta.dataSource && (
              <span className={`badge ${meta.demoMode ? 'badge-medium' : 'badge-neutral'}`}>
                {meta.dataSource}
              </span>
            )}
          </div>
        </header>

        <main className="page-content" key={envKey}>
          <Routes>
            <Route path="/" element={<OverviewPage showToast={showToast} onMetaChange={setMeta} />} />
            <Route path="/s3" element={<S3OverviewPage showToast={showToast} onMetaChange={setMeta} />} />
            <Route path="/s3/buckets/:bucketName" element={<BucketDetailPage showToast={showToast} />} />
            <Route path="/findings" element={<FindingsPage showToast={showToast} />} />
            <Route path="/recommendations" element={<RecommendationsPage />} />
            <Route path="/findings/:findingId" element={<FindingDetailPage showToast={showToast} demoMode={meta.demoMode} />} />
            <Route path="/scans" element={<ScanHistoryPage />} />
            <Route path="/ec2" element={<Ec2ModulePage showToast={showToast} />} />
            <Route path="/iam" element={<IamModulePage showToast={showToast} />} />
            <Route path="/cloudtrail" element={<CloudTrailModulePage showToast={showToast} />} />
            <Route path="/cloudwatch" element={<CloudWatchModulePage showToast={showToast} />} />
            <Route path="/localstack-lab" element={<LocalStackLabPage />} />
            <Route path="/settings" element={<SettingsPage showToast={showToast} />} />
          </Routes>
        </main>
      </div>
      <Toast toast={toast} onClose={() => setToast(null)} />
    </div>
  );
}

export default function App() {
  return (
    <BrowserRouter basename={import.meta.env.BASE_URL}>
      <AppLayout />
    </BrowserRouter>
  );
}
