import apiClient from './client';
import type { Notification } from '@/lib/types';

export const notificationApi = {
  getAll: (params?: { unread?: boolean; page?: number }) =>
    apiClient.get<Notification[]>('/notifications', { params }).then((r) => r.data),

  markRead: (id: string) =>
    apiClient.patch(`/notifications/${id}/read`).then((r) => r.data),

  markAllRead: () =>
    apiClient.post('/notifications/mark-all-read').then((r) => r.data),

  getUnreadCount: () =>
    apiClient.get<{ count: number }>('/notifications/unread-count').then((r) => r.data),
};
