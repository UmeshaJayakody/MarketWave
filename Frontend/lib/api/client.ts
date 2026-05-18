import axios, { AxiosError, InternalAxiosRequestConfig } from 'axios';

// SSR (server.js inside Docker): NEXT_PUBLIC_API_URL = http://api-gateway/api from docker-compose
// CSR (browser): falls back to nginx on port 80 which routes each /api/* to the correct service
const BASE = process.env.NEXT_PUBLIC_API_URL || 'http://localhost/api';

export const apiClient = axios.create({
  baseURL: BASE,
  headers: { 'Content-Type': 'application/json' },
  timeout: 30_000,
});

let isRefreshing = false;
let failedQueue: Array<{ resolve: (v: unknown) => void; reject: (e: unknown) => void }> = [];

function processQueue(error: unknown, token: string | null = null) {
  failedQueue.forEach((p) => (error ? p.reject(error) : p.resolve(token)));
  failedQueue = [];
}

apiClient.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  if (typeof window !== 'undefined') {
    try {
      const stored = localStorage.getItem('mw-auth');
      const state = stored ? JSON.parse(stored) : null;
      const token = state?.state?.accessToken;
      if (token) config.headers.Authorization = `Bearer ${token}`;
    } catch {}
  }
  return config;
});

apiClient.interceptors.response.use(
  (res) => res,
  async (error: AxiosError) => {
    const original = error.config as InternalAxiosRequestConfig & { _retry?: boolean };
    if (error.response?.status === 401 && !original._retry) {
      if (isRefreshing) {
        return new Promise((resolve, reject) => {
          failedQueue.push({ resolve, reject });
        }).then((token) => {
          original.headers.Authorization = `Bearer ${token}`;
          return apiClient(original);
        });
      }
      original._retry = true;
      isRefreshing = true;
      try {
        const stored = localStorage.getItem('mw-auth');
        const state = stored ? JSON.parse(stored) : null;
        const refreshToken = state?.state?.refreshToken;
        if (refreshToken) {
          const { data } = await axios.post(`${BASE}/auth/refresh`, { refreshToken });
          const newToken = data.accessToken;
          const authState = JSON.parse(localStorage.getItem('mw-auth') ?? '{}');
          authState.state.accessToken = newToken;
          localStorage.setItem('mw-auth', JSON.stringify(authState));
          processQueue(null, newToken);
          original.headers.Authorization = `Bearer ${newToken}`;
          return apiClient(original);
        }
      } catch (refreshErr) {
        processQueue(refreshErr, null);
        if (typeof window !== 'undefined') {
          localStorage.removeItem('mw-auth');
          window.location.href = '/login';
        }
      } finally {
        isRefreshing = false;
      }
    }
    return Promise.reject(error);
  }
);

export default apiClient;
