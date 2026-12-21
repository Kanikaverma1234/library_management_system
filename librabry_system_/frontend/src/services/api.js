import axios from 'axios';

const http = axios.create({ baseURL: '/', headers: { Accept: 'application/json' } });
let accessToken = null;
let refreshToken = null;
let refreshPromise = null;
const tokenStorageKey = 'supreme-library.auth-tokens';

export function setTokens(tokens) {
  accessToken = tokens?.accessToken || null;
  refreshToken = tokens?.refreshToken || null;
  if (refreshToken) {
    sessionStorage.setItem(tokenStorageKey, JSON.stringify({ refreshToken }));
  } else {
    sessionStorage.removeItem(tokenStorageKey);
  }
}

export function restoreTokens() {
  const stored = sessionStorage.getItem(tokenStorageKey);
  if (!stored) return null;
  try {
    const tokens = JSON.parse(stored);
    if (!tokens?.refreshToken) {
      clearTokens();
      return null;
    }
    accessToken = null;
    refreshToken = tokens.refreshToken;
    return { accessToken, refreshToken };
  } catch {
    clearTokens();
    return null;
  }
}

export function clearTokens() {
  accessToken = null;
  refreshToken = null;
  sessionStorage.removeItem(tokenStorageKey);
}

export function getRefreshToken() {
  return refreshToken;
}


http.interceptors.request.use((config) => {
  const isPublicAuthEndpoint = [
    '/api/auth/login',
    '/api/auth/refresh',
    '/api/auth/logout'
  ].some((path) => config.url?.includes(path));

  if (isPublicAuthEndpoint) {
    config.headers?.delete?.('Authorization');

    if (config.headers) {
      delete config.headers.Authorization;
      delete config.headers.authorization;
    }

    return config;
  }

  if (accessToken) {
    config.headers.Authorization = `Bearer ${accessToken}`;
  }

  return config;
});


http.interceptors.response.use(
  (response) => response,
  async (error) => {
    if (import.meta.env.DEV && error.response?.status === 500) {
      try {
        await axios.get('/actuator/health', { timeout: 2500 });
      } catch {
        error.backendUnavailable = true;
      }
    }

    const config = error.config;
    if (error.response?.status !== 401 || !config || config._authRetried
      || config.url?.includes('/api/auth/login')
      || config.url?.includes('/api/auth/refresh')
      || config.url?.includes('/api/auth/logout')
      || !refreshToken) {
      if (error.response?.status === 401 && refreshToken) {
        clearTokens();
        window.dispatchEvent(new Event('session-expired'));
      }
      return Promise.reject(error);
    }
    config._authRetried = true;
    try {
      if (!refreshPromise) {
        refreshPromise = axios.post('/api/auth/refresh', { refreshToken })
          .then((response) => {
            const tokens = response.data?.data;
            if (!tokens?.accessToken || !tokens?.refreshToken) {
              throw new Error('Refresh response did not contain valid tokens.');
            }
            setTokens(tokens);
            return tokens;
          })
          .finally(() => { refreshPromise = null; });
      }
      const tokens = await refreshPromise;
      config.headers.Authorization = `Bearer ${tokens.accessToken}`;
      return http(config);
    } catch (refreshError) {
      clearTokens();
      window.dispatchEvent(new Event('session-expired'));
      return Promise.reject(refreshError);
    }
  }
);

export function unwrap(response) {
  const body = response?.data;
  if (body && Object.hasOwn(body, 'success')) {
    if (!body.success) throw new Error(body.message || 'The request could not be completed.');
    return body.data;
  }
  return body;
}

export function errorMessage(error) {
  if (error?.backendUnavailable) {
    return 'The backend API is not running or is unreachable. Start the Spring Boot backend and retry.';
  }
  if (error?.response?.status >= 500) {
    const requestPath = error.config?.url;
    const serverMessage = error.response?.data?.message || error.response?.data?.error;
    return requestPath
      ? `${serverMessage || 'The server failed while processing the request.'} Request: ${requestPath}. Check the backend log for details.`
      : `${serverMessage || 'The server encountered an internal error.'} Check the backend log for details.`;
  }
  return error?.response?.data?.message || error?.response?.data?.error
    || error?.message || 'The request could not be completed.';
}

const get = (url, config) => http.get(url, config).then(unwrap);
const post = (url, data, config) => http.post(url, data, config).then(unwrap);
const put = (url, data, config) => http.put(url, data, config).then(unwrap);
const patch = (url, data, config) => http.patch(url, data, config).then(unwrap);
const del = (url, config) => http.delete(url, config).then(unwrap);
const query = (params) => ({ params });

export const authApi = {
  login: (identifier, password) => post('/api/auth/login', { identifier, password }),
  refresh: (token) => post('/api/auth/refresh', { refreshToken: token }),
  logout: (token) => post('/api/auth/logout', { refreshToken: token }),
  me: () => get('/api/auth/me')
};

export const libraryApi = {
  publicDetails: () => get('/api/public/library'),
  list: (params = {}) => get('/api/libraries', query(params)),
  get: (libraryId) => get(`/api/libraries/${libraryId}`),
  create: (body) => post('/api/libraries', body),
  update: (libraryId, body) => put(`/api/libraries/${libraryId}`, body),
  deactivate: (libraryId) => del(`/api/libraries/${libraryId}`)
};

export const userApi = {
  create: (body) => post('/api/admin/users', body),
  replaceRoles: (userId, roles) => put(`/api/admin/users/${userId}/roles`, { roles })
};

export const candidateApi = {
  list: (libraryId, params = {}) => get(`/api/libraries/${libraryId}/candidates`, query(params)),
  get: (libraryId, candidateId) => get(`/api/libraries/${libraryId}/candidates/${candidateId}`),
  create: (libraryId, body) => post(`/api/libraries/${libraryId}/candidates`, body),
  update: (libraryId, candidateId, body) => put(`/api/libraries/${libraryId}/candidates/${candidateId}`, body),
  status: (libraryId, candidateId, status) => patch(`/api/libraries/${libraryId}/candidates/${candidateId}/status`, { status }),
  uploadPhoto: (libraryId, candidateId, file) => {
    const form = new FormData();
    form.append('photo', file);
    return post(`/api/libraries/${libraryId}/candidates/${candidateId}/photo`, form);
  },
  photoUrl: (libraryId, candidateId) => `/api/libraries/${libraryId}/candidates/${candidateId}/photo`,
  current: () => get('/api/candidates/me'),
  updateCurrent: (body) => put('/api/candidates/me', body),
  uploadCurrentPhoto: (file) => {
    const form = new FormData();
    form.append('photo', file);
    return post('/api/candidates/me/photo', form);
  },
  currentPhotoUrl: '/api/candidates/me/photo'
};

export const facilityApi = {
  floors: (libraryId) => get(`/api/libraries/${libraryId}/floors`),
  createFloor: (libraryId, body) => post(`/api/libraries/${libraryId}/floors`, body),
  updateFloor: (libraryId, floorId, body) => put(`/api/libraries/${libraryId}/floors/${floorId}`, body),
  deactivateFloor: (libraryId, floorId) => del(`/api/libraries/${libraryId}/floors/${floorId}`),
  rooms: (libraryId, params = {}) => get(`/api/libraries/${libraryId}/rooms`, query(params)),
  createRoom: (libraryId, body) => post(`/api/libraries/${libraryId}/rooms`, body),
  updateRoom: (libraryId, roomId, body) => put(`/api/libraries/${libraryId}/rooms/${roomId}`, body),
  deactivateRoom: (libraryId, roomId) => del(`/api/libraries/${libraryId}/rooms/${roomId}`),
  seats: (libraryId, params = {}) => get(`/api/libraries/${libraryId}/seats`, query(params)),
  seatMap: (libraryId, params = {}) => get(`/api/libraries/${libraryId}/seats/map`, query(params)),
  createSeat: (libraryId, roomId, body) => post(`/api/libraries/${libraryId}/seats/rooms/${roomId}`, body),
  createSeatsBulk: (libraryId, roomId, seats) => post(`/api/libraries/${libraryId}/seats/rooms/${roomId}/bulk`, { seats }),
  updateSeat: (libraryId, seatId, body) => put(`/api/libraries/${libraryId}/seats/${seatId}`, body),
  deactivateSeat: (libraryId, seatId) => del(`/api/libraries/${libraryId}/seats/${seatId}`),
  allocationSeats: (libraryId, params = {}) => get(`/api/libraries/${libraryId}/allocations/seats`, query(params))
};

export const allocationApi = {
  allocate: (libraryId, candidateId, seatId) => post(`/api/libraries/${libraryId}/allocations`, { candidateId, seatId }),
  reassign: (libraryId, candidateId, seatId) => post(`/api/libraries/${libraryId}/allocations/${candidateId}/reassign`, { seatId }),
  release: (libraryId, candidateId, reason) => post(`/api/libraries/${libraryId}/allocations/${candidateId}/release`, reason ? { reason } : null),
  current: (libraryId, candidateId) => get(`/api/libraries/${libraryId}/candidates/${candidateId}/allocation`),
  history: (libraryId, candidateId) => get(`/api/libraries/${libraryId}/candidates/${candidateId}/allocation/history`),
  currentCandidate: () => get('/api/candidates/me/seat')
};

export const attendanceApi = {
  list: (libraryId, params = {}) => get(`/api/libraries/${libraryId}/attendance`, query(params)),
  checkIn: (libraryId, candidateId) => post(`/api/libraries/${libraryId}/attendance/check-in`, { candidateId }),
  checkOut: (libraryId, candidateId) => post(`/api/libraries/${libraryId}/attendance/${candidateId}/check-out`),
  history: (libraryId, candidateId) => get(`/api/libraries/${libraryId}/attendance/candidates/${candidateId}`),
  summary: (libraryId, candidateId) => get(`/api/libraries/${libraryId}/attendance/candidates/${candidateId}/summary`),
  checkInCurrent: () => post('/api/candidates/me/attendance/check-in'),
  checkOutCurrent: () => post('/api/candidates/me/attendance/check-out'),
  currentHistory: () => get('/api/candidates/me/attendance'),
  currentSummary: () => get('/api/candidates/me/attendance/summary')
};

export const subscriptionApi = {
  globalPlans: () => get('/api/subscription-plans'),
  globalPlansManage: () => get('/api/subscription-plans/manage'),
  createGlobalPlan: (body) => post('/api/subscription-plans', body),
  updateGlobalPlan: (planId, body) => put(`/api/subscription-plans/${planId}`, body),
  availablePlans: (libraryId) => get(`/api/libraries/${libraryId}/subscription-plans`),
  libraryPlans: (libraryId) => get(`/api/libraries/${libraryId}/subscription-plans/manage`),
  createLibraryPlan: (libraryId, body) => post(`/api/libraries/${libraryId}/subscription-plans`, body),
  updateLibraryPlan: (libraryId, planId, body) => put(`/api/libraries/${libraryId}/subscription-plans/${planId}`, body),
  activate: (libraryId, candidateId, planId) => post(`/api/libraries/${libraryId}/candidates/${candidateId}/subscriptions`, { planId }),
  renew: (libraryId, candidateId, planId) => post(`/api/libraries/${libraryId}/candidates/${candidateId}/subscriptions/renew`, { planId }),
  extend: (libraryId, candidateId, additionalDays) => post(`/api/libraries/${libraryId}/candidates/${candidateId}/subscriptions/extend`, { additionalDays }),
  cancel: (libraryId, candidateId) => post(`/api/libraries/${libraryId}/candidates/${candidateId}/subscriptions/cancel`),
  current: (libraryId, candidateId) => get(`/api/libraries/${libraryId}/candidates/${candidateId}/subscriptions/current`),
  history: (libraryId, candidateId) => get(`/api/libraries/${libraryId}/candidates/${candidateId}/subscriptions/history`),
  events: (libraryId, candidateId) => get(`/api/libraries/${libraryId}/candidates/${candidateId}/subscriptions/events`),
  trial: (libraryId, candidateId) => get(`/api/libraries/${libraryId}/candidates/${candidateId}/trial`),
  currentCandidate: () => get('/api/candidates/me/subscriptions/current'),
  historyCandidate: () => get('/api/candidates/me/subscriptions/history'),
  trialCandidate: () => get('/api/candidates/me/trial'),
  financialCandidate: () => get('/api/candidates/me/subscriptions/financial-summary')
};

export const paymentApi = {
  receive: (libraryId, candidateId, subscriptionId, idempotencyKey, body) => post(
    `/api/libraries/${libraryId}/candidates/${candidateId}/subscriptions/${subscriptionId}/payments`,
    body, { headers: { 'Idempotency-Key': idempotencyKey } }
  ),
  refund: (libraryId, paymentId, body) => post(`/api/libraries/${libraryId}/payments/${paymentId}/refunds`, body),
  list: (libraryId, params = {}) => get(`/api/libraries/${libraryId}/payments`, query(params)),
  candidateList: (libraryId, candidateId, params = {}) => get(`/api/libraries/${libraryId}/candidates/${candidateId}/payments`, query(params)),
  candidateHistory: (params = {}) => get('/api/candidates/me/payments', query(params)),
  refunds: (libraryId, paymentId) => get(`/api/libraries/${libraryId}/payments/${paymentId}/refunds`),
  financial: (libraryId, subscriptionId) => get(`/api/libraries/${libraryId}/subscriptions/${subscriptionId}/financial-summary`),
  candidateFinancial: () => get('/api/candidates/me/subscriptions/financial-summary'),
  receipt: (paymentId) => get(`/api/payments/${paymentId}/receipt`),
  candidateReceipt: (paymentId) => get(`/api/candidates/me/payments/${paymentId}/receipt`),
  printReceiptUrl: (paymentId, isCandidate = false) => isCandidate
    ? `/api/candidates/me/payments/${paymentId}/receipt/print` : `/api/payments/${paymentId}/receipt/print`
};

export const notificationApi = {
  list: (params = {}) => get('/api/notifications/me', query(params)),
  unread: () => get('/api/notifications/me/unread-count'),
  markRead: (notificationId) => patch(`/api/notifications/me/${notificationId}/read`),
  markAllRead: () => patch('/api/notifications/me/read-all'),
  preferences: () => get('/api/notifications/me/preferences'),
  updatePreference: (type, body) => put(`/api/notifications/me/preferences/${type}`, body),
  announce: (libraryId, body) => post(`/api/libraries/${libraryId}/announcements`, body)
};

export const reportApi = {
  dashboard: async (libraryId) => {
    const url = libraryId
      ? `/api/libraries/${libraryId}/reports/dashboard`
      : '/api/admin/reports/dashboard';
    const requestId = crypto.randomUUID();
    const startedAt = new Date().toISOString();
    const started = performance.now();
    try {
      const response = await http.get(url, { headers: { 'X-Request-ID': requestId } });
      return {
        summary: unwrap(response),
        requestId: response.data?.requestId || response.headers['x-request-id'] || requestId,
        diagnostics: response.data?.diagnostics || [],
        apiStep: {
          stage: 'Frontend API request',
          operation: `GET ${url}`,
          status: 'SUCCESS',
          startedAt,
          completedAt: new Date().toISOString(),
          durationMs: Math.round(performance.now() - started)
        }
      };
    } catch (error) {
      error.dashboardRequest = {
        requestId,
        step: {
          stage: 'Frontend API request',
          operation: `GET ${url}`,
          status: 'FAILED',
          startedAt,
          completedAt: new Date().toISOString(),
          durationMs: Math.round(performance.now() - started),
          errorMessage: error.response?.data?.message || error.message,
          exceptionClass: error.name
        }
      };
      throw error;
    }
  },
  dashboardCharts: (libraryId, from, to) => get(
    `/api/libraries/${libraryId}/reports/dashboard/charts`,
    query({ from, to })
  ),
  report: (type, libraryId, params = {}) => libraryId
    ? get(`/api/libraries/${libraryId}/reports/${type}`, query(params))
    : get(`/api/admin/reports/${type}`, query(params)),
  exportUrl: (type, libraryId, params = {}) => {
    const base = libraryId ? `/api/libraries/${libraryId}/reports/${type}/export` : `/api/admin/reports/${type}/export`;
    const search = new URLSearchParams(Object.entries(params).filter(([, value]) => value != null && value !== '')).toString();
    return search ? `${base}?${search}` : base;
  }
};

export const auditApi = {
  library: (libraryId, params = {}) => get(`/api/libraries/${libraryId}/audit-logs`, query(params)),
  system: (params = {}) => get('/api/admin/audit-logs', query(params))
};

export function download(url, filename) {
  return http.get(url, { responseType: 'blob' }).then((response) => {
    const objectUrl = URL.createObjectURL(response.data);
    const anchor = document.createElement('a');
    anchor.href = objectUrl;
    anchor.download = filename;
    anchor.click();
    URL.revokeObjectURL(objectUrl);
  });
}

export function openPrintReceipt(url) {
  const receiptWindow = window.open('', '_blank');
  if (!receiptWindow) return Promise.reject(new Error('Allow pop-ups to open the printable receipt.'));
  return http.get(url, { responseType: 'text', headers: { Accept: 'text/html' } }).then((response) => {
    receiptWindow.opener = null;
    receiptWindow.document.open();
    receiptWindow.document.write(response.data);
    receiptWindow.document.close();
  }).catch((error) => {
    receiptWindow.close();
    throw error;
  });
}

export default http;
