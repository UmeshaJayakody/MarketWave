import apiClient from './client';
import type { AuthResponse, LoginRequest, RegisterRequest, User, UserSettings } from '@/lib/types';

export const authApi = {
  login: (data: LoginRequest) =>
    apiClient.post<AuthResponse>('/auth/login', data).then((r) => r.data),

  register: (data: RegisterRequest) =>
    apiClient.post<AuthResponse>('/auth/register', data).then((r) => r.data),

  logout: () =>
    apiClient.post('/auth/logout').then((r) => r.data),

  forgotPassword: (email: string) =>
    apiClient.post('/auth/forgot-password', { email }).then((r) => r.data),

  resetPassword: (token: string, password: string) =>
    apiClient.post('/auth/reset-password', { token, password }).then((r) => r.data),

  verifyEmail: (token: string) =>
    apiClient.post('/auth/verify-email', { token }).then((r) => r.data),

  getMe: () =>
    apiClient.get<User>('/me').then((r) => r.data),

  updateMe: (data: Partial<User>) =>
    apiClient.patch<User>('/me', data).then((r) => r.data),

  getSettings: () =>
    apiClient.get<UserSettings>('/me/settings').then((r) => r.data),

  updateSettings: (data: Partial<UserSettings>) =>
    apiClient.patch<UserSettings>('/me/settings', data).then((r) => r.data),

  getDashboard: () =>
    apiClient.get('/me/dashboard').then((r) => r.data),

  uploadAvatar: (file: File) => {
    const fd = new FormData();
    fd.append('file', file);
    return apiClient.post<{ url: string }>('/me/avatar', fd, {
      headers: { 'Content-Type': 'multipart/form-data' },
    }).then((r) => r.data);
  },
};
