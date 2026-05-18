import apiClient from './client';
import type { BlogPost, BlogTag, PaginatedResponse } from '@/lib/types';

export const blogApi = {
  getPosts: (params?: { page?: number; tagSlug?: string; q?: string }) =>
    apiClient.get<PaginatedResponse<BlogPost>>('/blog/posts', { params }).then((r) => r.data),

  getPostBySlug: (slug: string) =>
    apiClient.get<BlogPost>(`/blog/posts/${slug}`).then((r) => r.data),

  getTags: () =>
    apiClient.get<BlogTag[]>('/blog/tags').then((r) => r.data),

  adminCreate: (data: Partial<BlogPost>) =>
    apiClient.post<BlogPost>('/admin/blog/posts', data).then((r) => r.data),

  adminUpdate: (id: string, data: Partial<BlogPost>) =>
    apiClient.patch<BlogPost>(`/admin/blog/posts/${id}`, data).then((r) => r.data),

  adminPublish: (id: string) =>
    apiClient.post<BlogPost>(`/admin/blog/posts/${id}/publish`).then((r) => r.data),

  adminDelete: (id: string) =>
    apiClient.delete(`/admin/blog/posts/${id}`).then((r) => r.data),
};
