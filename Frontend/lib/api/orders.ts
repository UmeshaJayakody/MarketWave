import apiClient from './client';
import type { OrderRequest, OrderMatch, PaginatedResponse } from '@/lib/types';

export const orderApi = {
  getMyRequests: (params?: { status?: string; page?: number }) =>
    apiClient.get<PaginatedResponse<OrderRequest>>('/me/order-requests', { params }).then((r) => r.data),

  create: (data: Partial<OrderRequest>) =>
    apiClient.post<OrderRequest>('/order-requests', data).then((r) => r.data),

  getById: (id: string) =>
    apiClient.get<OrderRequest>(`/order-requests/${id}`).then((r) => r.data),

  getMatches: (id: string) =>
    apiClient.get<OrderMatch[]>(`/order-requests/${id}/matches`).then((r) => r.data),

  cancel: (id: string) =>
    apiClient.patch<OrderRequest>(`/order-requests/${id}`, { status: 'CLOSED' }).then((r) => r.data),
};
