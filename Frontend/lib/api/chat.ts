import apiClient from './client';
import type { Conversation, Message } from '@/lib/types';

export const chatApi = {
  getConversations: () =>
    apiClient.get<Conversation[]>('/me/conversations').then((r) => r.data),

  getOrCreateConversation: (sellerId: string, adId?: string) =>
    apiClient.post<Conversation>('/chat/conversations', { sellerId, adId }).then((r) => r.data),

  getMessages: (conversationId: string, params?: { page?: number }) =>
    apiClient.get<Message[]>(`/chat/conversations/${conversationId}/messages`, { params }).then((r) => r.data),

  sendMessage: (conversationId: string, content: string) =>
    apiClient.post<Message>(`/chat/conversations/${conversationId}/messages`, { content }).then((r) => r.data),

  markRead: (conversationId: string) =>
    apiClient.post(`/chat/conversations/${conversationId}/read`).then((r) => r.data),
};
