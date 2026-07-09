import { api } from "@/lib/api/client";
import { query } from "@/lib/api/query";
import type { Page } from "@/lib/listings/types";
import type { AppNotification, NotificationCategory, NotificationPreference } from "./types";

export const notificationsApi = {
  feed: (cursor?: string | null, limit = 20) => api<Page<AppNotification>>(`/api/v1/notifications${query({ cursor, limit })}`),
  unreadCount: () => api<{ count: number }>("/api/v1/notifications/unread-count"),
  markRead: (id: string) => api<AppNotification>(`/api/v1/notifications/${id}/read`, { method: "POST" }),
  markAllRead: () => api<{ count: number }>("/api/v1/notifications/read-all", { method: "POST" }),
  preferences: () => api<NotificationPreference[]>("/api/v1/notifications/preferences"),
  updatePreferences: (changes: { category: NotificationCategory; inApp: boolean; email: boolean }[]) =>
    api<NotificationPreference[]>("/api/v1/notifications/preferences", { method: "PUT", body: changes }),
};
