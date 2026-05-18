import apiClient from './client';
import type { Preorder, PreorderMessage, PaginatedResponse } from '@/lib/types';

export const preorderApi = {
  create: (data: {
    adId: string; customerName?: string; customerEmail?: string; customerPhone?: string;
    message?: string; budgetMin?: number; budgetMax?: number; currency?: string;
    availableFrom?: string; depositAmount?: number;
  }) => apiClient.post<Preorder>('/preorders', data).then((r) => r.data),

  getMyPreorders: (params?: { status?: string; page?: number }) =>
    apiClient.get<PaginatedResponse<Preorder>>('/me/preorders', { params }).then((r) => r.data),

  getById: (id: string) =>
    apiClient.get<Preorder>(`/preorders/${id}`).then((r) => r.data),

  update: (id: string, data: { status?: string; note?: string }) =>
    apiClient.patch<Preorder>(`/preorders/${id}`, data).then((r) => r.data),

  getMessages: (id: string) =>
    apiClient.get<PreorderMessage[]>(`/preorders/${id}/messages`).then((r) => r.data),

  sendMessage: (id: string, message: string) =>
    apiClient.post<PreorderMessage>(`/preorders/${id}/messages`, { message }).then((r) => r.data),

  getSellerInbox: (params?: { status?: string; page?: number }) =>
    apiClient.get<PaginatedResponse<Preorder>>('/me/preorders', { params: { ...params, role: 'seller' } }).then((r) => r.data),
};
