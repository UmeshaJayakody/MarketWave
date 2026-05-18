import apiClient from './client';
import type { User, PaginatedResponse } from '@/lib/types';

export const adminApi = {
  getUsers: (params?: { page?: number; q?: string; status?: string }) =>
    apiClient.get<PaginatedResponse<User>>('/admin/users', { params }).then((r) => r.data),

  updateUser: (id: string, data: { status?: string; role?: string }) =>
    apiClient.patch<User>(`/admin/users/${id}`, data).then((r) => r.data),

  getDashboardStats: () =>
    apiClient.get<{
      totalUsers: number; totalAds: number; totalStores: number;
      pendingAds: number; activeAds: number; totalRevenue: number;
      verifiedStores?: number; monthlyRevenue?: number;
    }>('/admin/stats').then((r) => r.data),

  getAuditLog: (params?: { page?: number }) =>
    apiClient.get('/admin/audit-log', { params }).then((r) => r.data),
};
