import React from 'react';
import { NavLink } from 'react-router-dom';
import {
  LayoutDashboard,
  Database,
  Server,
  KeyRound,
  Activity,
  LineChart,
  ShieldAlert,
  Lightbulb,
  History,
  Settings,
  LogOut,
  BookOpen,
} from 'lucide-react';

const mainLinks = [
  { to: '/', label: 'Overview', icon: LayoutDashboard, live: true, end: true },
  { to: '/s3', label: 'S3 Security', icon: Database, live: true },
  { to: '/findings', label: 'Security Findings', icon: ShieldAlert, live: true },
  { to: '/recommendations', label: 'Recommendations', icon: Lightbulb, live: true },
  { to: '/scans', label: 'Scan History', icon: History, live: true },
];

const futureLinks = [
  { to: '/ec2', label: 'EC2 Monitoring', icon: Server, live: true },
  { to: '/iam', label: 'IAM Security', icon: KeyRound, live: true },
  { to: '/cloudtrail', label: 'CloudTrail Activity', icon: Activity, live: true },
  { to: '/cloudwatch', label: 'CloudWatch Monitoring', icon: LineChart, live: true },
];

export function Sidebar({ isOpen, onClose, dataSource, session, onLogout }) {
  return (
    <>
      {isOpen && (
        <div
          onClick={onClose}
          style={{
            position: 'fixed',
            inset: 0,
            background: 'rgba(0,0,0,0.4)',
            zIndex: 35,
          }}
        />
      )}
      <aside className={`sidebar ${isOpen ? 'open' : ''}`}>
        <div className="sidebar-brand">
          <div className="brand-mark">A</div>
          <div>
            <div className="brand-title">ADOUD</div>
            <div className="brand-sub">Cloud Security Platform</div>
          </div>
        </div>

        <nav className="sidebar-nav">
          <div className="nav-section-label">Active Modules</div>
          {mainLinks.map(({ to, label, icon: Icon, end }) => (
            <NavLink
              key={to}
              to={to}
              end={end}
              onClick={onClose}
              className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}
            >
              <Icon size={17} />
              <span>{label}</span>
              <span className="nav-pill live">LIVE</span>
            </NavLink>
          ))}

          <div className="nav-section-label">Connected &amp; Planned Modules</div>
          {futureLinks.map(({ to, label, icon: Icon, live }) => (
            <NavLink
              key={to}
              to={to}
              onClick={onClose}
              className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}
            >
              <Icon size={17} />
              <span>{label}</span>
              <span className={`nav-pill ${live ? 'live' : ''}`}>{live ? 'LIVE' : 'Soon'}</span>
            </NavLink>
          ))}

          <div className="nav-section-label">System</div>
          <NavLink
            to="/localstack-lab"
            onClick={onClose}
            className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}
          >
            <BookOpen size={17} />
            <span>LocalStack Lab</span>
          </NavLink>
          <NavLink
            to="/settings"
            onClick={onClose}
            className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}
          >
            <Settings size={17} />
            <span>Settings</span>
          </NavLink>
        </nav>

        <div className="sidebar-footer">
          <div style={{ fontSize: 11, textTransform: 'uppercase', letterSpacing: '0.06em', marginBottom: 4 }}>
            Active Cloud Session
          </div>
          <strong style={{ color: dataSource === 'DEMO_SIMULATED' ? '#F2CC7C' : '#FFFFFF', display: 'block' }}>
            {dataSource || 'LOCALSTACK'}
          </strong>
          {session?.maskedAccessKeyId && (
            <div className="mono" style={{ fontSize: 11, color: '#D1C5B8', marginTop: 2 }}>
              ID: {session.maskedAccessKeyId}
            </div>
          )}
          <button
            type="button"
            onClick={onLogout}
            className="btn btn-secondary btn-sm"
            style={{ width: '100%', marginTop: 10, background: '#241F1B', color: '#F2CC7C', borderColor: '#3A312A' }}
          >
            <LogOut size={13} /> Switch Account / Login
          </button>
        </div>
      </aside>
    </>
  );
}
