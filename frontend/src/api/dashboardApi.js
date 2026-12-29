import { apiRequest, buildQuery } from './client';

export const dashboardApi = {
  getOverview: () => apiRequest('/dashboard/overview'),
  getSecuritySummary: () => apiRequest('/dashboard/security-summary'),
  getRecentAlerts: () => apiRequest('/dashboard/recent-alerts'),
  getServiceStatus: () => apiRequest('/modules/status'),
  getScanHistory: () => apiRequest('/scans/history'),
  runAllScans: () => apiRequest('/scans/all', { method: 'POST' }),
  runModuleScan: (moduleKey) => apiRequest(`/scans/${encodeURIComponent(moduleKey)}`, { method: 'POST' }),
  getUnifiedFindings: (params) => apiRequest(`/findings${buildQuery(params)}`),
  getUnifiedFinding: (id) => apiRequest(`/findings/${encodeURIComponent(id)}`),
  verifyUnifiedFinding: (id) =>
    apiRequest(`/findings/${encodeURIComponent(id)}/verify`, { method: 'POST' }),
  updateUnifiedFindingStatus: (id, status) =>
    apiRequest(`/findings/${encodeURIComponent(id)}/status`, {
      method: 'PUT',
      body: JSON.stringify({ status }),
    }),
  getAllResources: () => apiRequest('/resources'),
  getRecommendations: () => apiRequest('/recommendations'),
  getConnectionSettings: () => apiRequest('/settings/connection'),
  testConnection: () => apiRequest('/settings/connection/test', { method: 'POST' }),
  getAuditLogs: () => apiRequest('/settings/audit-logs'),
  listEnvironments: () => apiRequest('/environments'),
  getActiveEnvironment: () => apiRequest('/environments/active'),
  switchEnvironment: (environmentId) =>
    apiRequest('/environments/active', {
      method: 'PUT',
      body: JSON.stringify({ environmentId }),
    }),
  connectAwsEnvironment: (payload) =>
    apiRequest('/environments/aws/connect', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  connectLocalStackEnvironment: (payload) =>
    apiRequest('/environments/localstack/connect', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
};
