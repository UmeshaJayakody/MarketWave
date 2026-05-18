import apiClient from './client';
import type { Payment, PricingRule } from '@/lib/types';

export const paymentApi = {
  getPricing: (country: string, month?: string) =>
    apiClient.get<PricingRule[]>('/pricing', { params: { country, month } }).then((r) => r.data),

  createSession: (data: { purpose: string; referenceId?: string; country: string }) =>
    apiClient.post<{ paymentUrl: string; paymentId: string }>('/payments/create-session', data).then((r) => r.data),

  getPayment: (id: string) =>
    apiClient.get<Payment>(`/payments/${id}`).then((r) => r.data),

  getMyPayments: (params?: { page?: number }) =>
    apiClient.get<Payment[]>('/me/payments', { params }).then((r) => r.data),
};
