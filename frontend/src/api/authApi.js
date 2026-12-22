import { apiRequest } from './client';

export const authApi = {
  getSession: () => apiRequest('/auth/session'),
  login: (payload) =>
    apiRequest('/auth/login', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  logout: () => apiRequest('/auth/logout', { method: 'POST' }),
};
