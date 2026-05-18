import apiClient from './client';
import type { Store, StorePageConfig, StoreMedia, VehicleAd, PaginatedResponse } from '@/lib/types';

export const storeApi = {
  getBySlug: (slug: string) =>
    apiClient.get<Store>(`/stores/slug/${slug}`).then((r) => r.data),

  getById: (id: string) =>
    apiClient.get<Store>(`/stores/${id}`).then((r) => r.data),

  getPageConfig: (id: string) =>
    apiClient.get<StorePageConfig>(`/stores/${id}/page-config`).then((r) => r.data),

  updatePageConfig: (id: string, data: Partial<StorePageConfig>) =>
    apiClient.put<StorePageConfig>(`/stores/${id}/page-config`, data).then((r) => r.data),

  getMedia: (id: string) =>
    apiClient.get<StoreMedia[]>(`/stores/${id}/media`).then((r) => r.data),

  getAds: (id: string, params?: { page?: number; sort?: string }) =>
    apiClient.get<PaginatedResponse<VehicleAd>>(`/stores/${id}/ads`, { params }).then((r) => r.data),

  search: (params: { country?: string; page?: number; q?: string }) =>
    apiClient.get<PaginatedResponse<Store>>('/stores', { params }).then((r) => r.data),

  getMyStores: () =>
    apiClient.get<Store>('/stores/my').then((r) => [r.data]).catch(() => [] as Store[]),

  create: (data: Partial<Store>) =>
    apiClient.post<Store>('/stores', data).then((r) => r.data),

  update: (id: string, data: Partial<Store>) =>
    apiClient.put<Store>(`/stores/${id}`, data).then((r) => r.data),

  addMedia: (id: string, media: Omit<StoreMedia, 'id' | 'storeId'>[]) =>
    apiClient.post<StoreMedia[]>(`/stores/${id}/media`, media).then((r) => r.data),

  deleteMedia: (id: string, mediaId: string) =>
    apiClient.delete(`/stores/${id}/media/${mediaId}`).then((r) => r.data),

  adminGetStores: (params?: { page?: number; q?: string }) =>
    apiClient.get<PaginatedResponse<Store>>('/admin/stores', { params }).then((r) => r.data),

  adminUpdateStore: (id: string, data: { status?: string }) =>
    apiClient.patch<Store>(`/admin/stores/${id}`, data).then((r) => r.data),
};

export const storesApi = {
  getAll: () => storeApi.getMyStores(),
  getById: (id: number | string) => storeApi.getById(String(id)),
  getBySlug: (slug: string) => storeApi.getBySlug(slug),
  getByOwner: (_ownerId?: string) => storeApi.getMyStores(),
  getMediaForStore: (storeId: number | string) => storeApi.getMedia(String(storeId)),
  create: (data: Partial<Store>) => storeApi.create(data),
  update: (id: number | string, data: Partial<Store>) => storeApi.update(String(id), data),
  delete: (id: number | string) =>
    apiClient.delete<void>(`/stores/${id}`).then((r) => r.data),
  addMedia: (media: { storeId: number | string; url: string; mediaType: string; mediaView: string; sortOrder?: number }) =>
    storeApi.addMedia(String(media.storeId), [
      { url: media.url, mediaType: media.mediaType, mediaView: media.mediaView, sortOrder: media.sortOrder ?? 0 },
    ]),
  deleteMedia: (storeId: number | string, mediaId: string) =>
    storeApi.deleteMedia(String(storeId), mediaId),
};
