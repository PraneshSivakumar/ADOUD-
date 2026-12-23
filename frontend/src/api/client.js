const API_BASE = import.meta.env.VITE_API_BASE_URL || '/api';

export class ApiError extends Error {
  constructor(message, code = 'API_ERROR', status = 500) {
    super(message);
    this.code = code;
    this.status = status;
  }
}

export async function apiRequest(path, options = {}) {
  const controller = new AbortController();
  const timeoutId = setTimeout(() => controller.abort(), options.timeoutMs || 160000);

  try {
    const res = await fetch(`${API_BASE}${path}`, {
      headers: {
        'Content-Type': 'application/json',
        ...(options.headers || {}),
      },
      ...options,
      signal: controller.signal,
    });

    const text = await res.text();
    let payload = null;
    try {
      payload = text ? JSON.parse(text) : null;
    } catch {
      payload = null;
    }

    if (!res.ok) {
      const message =
        payload?.message || `Request failed with HTTP status ${res.status}`;
      const code = payload?.code || `HTTP_${res.status}`;
      throw new ApiError(message, code, res.status);
    }

    if (payload && payload.success === false) {
      throw new ApiError(payload.message || 'Operation failed', payload.code || 'ERROR', res.status);
    }

    return payload?.data !== undefined ? payload.data : payload;
  } catch (err) {
    if (err.name === 'AbortError') {
      throw new ApiError('Request timed out while waiting for the backend server.', 'TIMEOUT', 504);
    }
    if (err instanceof ApiError) {
      throw err;
    }
    throw new ApiError(
      'Unable to reach the ADOUD backend API. Verify the Spring Boot server is running on port 8080.',
      'NETWORK_ERROR',
      0
    );
  } finally {
    clearTimeout(timeoutId);
  }
}

export function buildQuery(params = {}) {
  const q = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== null && v !== '' && v !== 'ALL') {
      q.set(k, String(v));
    }
  });
  const str = q.toString();
  return str ? `?${str}` : '';
}
