import { apiRequest, buildQuery } from './client';

export const s3Api = {
  getOverview: () => apiRequest('/s3/overview'),
  listBuckets: (params) => apiRequest(`/s3/buckets${buildQuery(params)}`),
  getBucketDetail: (bucketName) =>
    apiRequest(`/s3/buckets/${encodeURIComponent(bucketName)}`),
  scanAll: () => apiRequest('/s3/scan', { method: 'POST' }),
  scanBucket: (bucketName) =>
    apiRequest(`/s3/scan/${encodeURIComponent(bucketName)}`, { method: 'POST' }),
  listFindings: (params) => apiRequest(`/s3/findings${buildQuery(params)}`),
  getFinding: (id) => apiRequest(`/s3/findings/${id}`),
  verifyFix: (id) => apiRequest(`/s3/findings/${id}/verify`, { method: 'POST' }),
  listScans: (params) => apiRequest(`/s3/scans${buildQuery(params)}`),
  simulateDemoFix: (findingId) =>
    apiRequest(`/s3/demo/simulate-fix/${findingId}`, { method: 'POST' }),
};
