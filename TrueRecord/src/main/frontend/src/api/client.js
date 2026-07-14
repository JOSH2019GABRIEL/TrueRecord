import axios from 'axios';

const TOKEN_KEY = 'recordiq.accessToken';
const REFRESH_KEY = 'recordiq.refreshToken';

export const tokenStore = {
  get access() { return localStorage.getItem(TOKEN_KEY); },
  get refresh() { return localStorage.getItem(REFRESH_KEY); },
  set(access, refresh) {
    localStorage.setItem(TOKEN_KEY, access);
    localStorage.setItem(REFRESH_KEY, refresh);
  },
  clear() {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(REFRESH_KEY);
  },
};

const api = axios.create({ baseURL: '/api/v1' });

api.interceptors.request.use((config) => {
  const token = tokenStore.access;
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

let refreshInFlight = null;

api.interceptors.response.use(
  (response) => response,
  async (error) => {
    const { config, response } = error;
    const isAuthEndpoint = config?.url?.startsWith('/auth/');

    if (response?.status === 401 && !isAuthEndpoint && !config._retried && tokenStore.refresh) {
      config._retried = true;
      try {
        refreshInFlight = refreshInFlight || api.post('/auth/refresh', { refreshToken: tokenStore.refresh });
        const { data } = await refreshInFlight;
        refreshInFlight = null;
        tokenStore.set(data.accessToken, data.refreshToken);
        config.headers.Authorization = `Bearer ${data.accessToken}`;
        return api.request(config);
      } catch (refreshError) {
        refreshInFlight = null;
        tokenStore.clear();
        window.location.href = '/login';
        return Promise.reject(refreshError);
      }
    }
    return Promise.reject(error);
  }
);

/** Pulls a readable message out of RecordIQ's ErrorResponse shape, falling back sensibly. */
export function apiErrorMessage(error) {
  return error?.response?.data?.message
    || error?.response?.data?.details?.join('; ')
    || error?.message
    || 'Something went wrong. Please try again.';
}

export default api;
