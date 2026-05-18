import apiClient from './client';
import type { GarageItem } from '@/lib/types';

export const garageApi = {
  getItems: () =>
    apiClient.get<GarageItem[]>('/me/garage').then((r) => r.data),

  create: (data: Partial<GarageItem>) =>
    apiClient.post<GarageItem>('/garage-items', data).then((r) => r.data),

  update: (id: string, data: Partial<GarageItem>) =>
    apiClient.patch<GarageItem>(`/garage-items/${id}`, data).then((r) => r.data),

  delete: (id: string) =>
    apiClient.delete(`/garage-items/${id}`).then((r) => r.data),

  estimate: (id: string) =>
    apiClient.post<{ estimatedPrice: number; currency: string }>(`/garage-items/${id}/estimate`).then((r) => r.data),
};
