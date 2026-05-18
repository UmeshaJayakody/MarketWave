import apiClient from './client';
import type {
  VehicleAd, VehicleAdFormData, VehicleMedia, VehicleBrand,
  VehicleModel, BodyType, AdCategory, PaginatedResponse, SearchFilters,
} from '@/lib/types';

export const vehicleApi = {
  // ─── Meta ───────────────────────────────────────────────────────────────
  getBrands: () =>
    apiClient.get<VehicleBrand[]>('/brands').then((r) => r.data),

  getModels: (brandId: number) =>
    apiClient.get<VehicleModel[]>(`/models?brandId=${brandId}`).then((r) => r.data),

  getBodyTypes: () =>
    apiClient.get<BodyType[]>('/body-types').then((r) => r.data),

  getCategories: () =>
    apiClient.get<AdCategory[]>('/categories').then((r) => r.data),

  getCountries: () => Promise.resolve([
    { code: 'LK', name: 'Sri Lanka' },
    { code: 'MV', name: 'Maldives' },
    { code: 'SG', name: 'Singapore' },
    { code: 'AU', name: 'Australia' },
    { code: 'GB', name: 'United Kingdom' },
    { code: 'US', name: 'United States' },
  ]),

  // ─── Ads ────────────────────────────────────────────────────────────────
  search: (filters: SearchFilters) => {
    const sortMap: Record<string, { sort: string; dir: string }> = {
      latest:      { sort: 'createdAt', dir: 'desc' },
      price_asc:   { sort: 'price',     dir: 'asc'  },
      price_desc:  { sort: 'price',     dir: 'desc' },
      most_viewed: { sort: 'views',     dir: 'desc' },
    };
    const { sort: sortKey, page, ...rest } = filters;
    const { sort, dir } = sortMap[sortKey ?? 'latest'] ?? sortMap['latest'];
    return apiClient.get<PaginatedResponse<VehicleAd>>('/ads/search', {
      params: { ...rest, sort, dir, page: (page ?? 1) - 1 },
    }).then((r) => r.data);
  },

  getFeatured: (country?: string) =>
    apiClient.get<VehicleAd[]>(`/ads/featured${country ? `?country=${country}` : ''}`).then((r) => r.data),

  getById: (id: string) =>
    apiClient.get<VehicleAd>(`/ads/${id}`).then((r) => r.data),

  getMedia: (adId: string) =>
    apiClient.get<VehicleMedia[]>(`/ads/${adId}/media`).then((r) => r.data),

  create: (data: VehicleAdFormData) =>
    apiClient.post<VehicleAd>('/ads', data).then((r) => r.data),

  update: (id: string, data: Partial<VehicleAdFormData>) =>
    apiClient.put<VehicleAd>(`/ads/${id}`, data).then((r) => r.data),

  publish: (id: string) =>
    apiClient.patch<VehicleAd>(`/ads/${id}/status`, { status: 'ACTIVE' }).then((r) => r.data),

  markSold: (id: string) =>
    apiClient.patch(`/ads/${id}/status`, { status: 'SOLD' }).then((r) => r.data),

  deactivate: (id: string) =>
    apiClient.patch(`/ads/${id}/status`, { status: 'INACTIVE' }).then((r) => r.data),

  delete: (id: string) =>
    apiClient.delete(`/ads/${id}`).then((r) => r.data),

  // ─── Media ──────────────────────────────────────────────────────────────
  getPresignedUrl: (filename: string, contentType: string) =>
    apiClient.post<{ uploadUrl: string; fileUrl: string }>('/media/presign-upload', {
      filename, contentType,
    }).then((r) => r.data),

  addMedia: (adId: string, media: Omit<VehicleMedia, 'id' | 'adId'>[]) =>
    apiClient.post<VehicleMedia[]>(`/ads/${adId}/media`, media).then((r) => r.data),

  deleteMedia: (adId: string, mediaId: string) =>
    apiClient.delete(`/ads/${adId}/media/${mediaId}`).then((r) => r.data),

  // ─── Likes ──────────────────────────────────────────────────────────────
  getLikeStatus: (adId: string) =>
    apiClient.get<{ liked: boolean; count: number }>(`/ads/${adId}/like`).then((r) => r.data),

  like: (adId: string) =>
    apiClient.post(`/ads/${adId}/like`).then((r) => r.data),

  unlike: (adId: string) =>
    apiClient.delete(`/ads/${adId}/like`).then((r) => r.data),

  // ─── My ads ─────────────────────────────────────────────────────────────
  getMyAds: (params?: { status?: string; page?: number }) =>
    apiClient.get<PaginatedResponse<VehicleAd>>('/ads/my', { params }).then((r) => r.data),

  getMyLikes: (_params?: { page?: number }) =>
    apiClient.get<VehicleAd[]>('/ads/liked').then((r) => ({
      content: r.data,
      totalElements: r.data.length,
      totalPages: 1,
      number: 0,
      size: r.data.length,
    } as PaginatedResponse<VehicleAd>)),

  // ─── Map ────────────────────────────────────────────────────────────────
  getMapAds: (params: { country?: string; bounds?: string }) =>
    apiClient.get<VehicleAd[]>('/ads/featured', { params }).then((r) => r.data),

  // ─── Admin ──────────────────────────────────────────────────────────────
  adminGetAds: (params?: { status?: string; page?: number; q?: string }) =>
    apiClient.get<PaginatedResponse<VehicleAd>>('/admin/ads', { params }).then((r) => r.data),

  adminUpdateAd: (id: string, data: { status?: string }) =>
    apiClient.patch<VehicleAd>(`/admin/ads/${id}`, data).then((r) => r.data),

  // ─── Brands admin ───────────────────────────────────────────────────────
  adminCreateBrand: (data: { name: string }) =>
    apiClient.post<VehicleBrand>('/admin/brands', data).then((r) => r.data),

  adminUpdateBrand: (id: number, data: { name: string }) =>
    apiClient.patch<VehicleBrand>(`/admin/brands/${id}`, data).then((r) => r.data),

  adminDeleteBrand: (id: number) =>
    apiClient.delete(`/admin/brands/${id}`).then((r) => r.data),

  adminCreateModel: (data: { brandId: number; name: string }) =>
    apiClient.post<VehicleModel>('/admin/models', data).then((r) => r.data),

  adminCreateCategory: (data: { name: string }) =>
    apiClient.post<AdCategory>('/admin/categories', data).then((r) => r.data),

  adminCreateBodyType: (data: { name: string }) =>
    apiClient.post<BodyType>('/admin/body-types', data).then((r) => r.data),
};
