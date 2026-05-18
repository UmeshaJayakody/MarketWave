import { apiClient } from './client';
import { VehicleAd, VehicleMedia } from '../types';

export const vehicleAdsApi = {
  getAll: async (): Promise<VehicleAd[]> => {
    const { data } = await apiClient.get('/ads/search', { params: { status: 'ACTIVE', size: 50 } });
    return data.content ?? data;
  },

  getById: async (id: string | number): Promise<VehicleAd> => {
    const { data } = await apiClient.get(`/ads/${id}`);
    return data;
  },

  getByOwner: async (_ownerId?: string): Promise<VehicleAd[]> => {
    const { data } = await apiClient.get('/ads/my');
    return data.content ?? data;
  },

  getByStore: async (storeId: string | number): Promise<VehicleAd[]> => {
    const { data } = await apiClient.get(`/ads/store/${storeId}`);
    return data.content ?? data;
  },

  searchByTitle: async (query: string): Promise<VehicleAd[]> => {
    const { data } = await apiClient.get('/ads/search', { params: { q: query, status: 'ACTIVE' } });
    return data.content ?? data;
  },

  filterByPrice: async (minPrice: number, maxPrice: number): Promise<VehicleAd[]> => {
    const { data } = await apiClient.get('/ads/search', {
      params: { priceMin: minPrice, priceMax: maxPrice, status: 'ACTIVE' },
    });
    return data.content ?? data;
  },

  create: async (vehicleAd: Omit<VehicleAd, 'id'>): Promise<VehicleAd> => {
    const { data } = await apiClient.post('/ads', vehicleAd);
    return data;
  },

  update: async (id: string | number, vehicleAd: Partial<VehicleAd>): Promise<VehicleAd> => {
    const { data } = await apiClient.put(`/ads/${id}`, vehicleAd);
    return data;
  },

  delete: async (id: string | number): Promise<void> => {
    await apiClient.delete(`/ads/${id}`);
  },

  getMediaForAd: async (adId: string | number): Promise<VehicleMedia[]> => {
    const { data } = await apiClient.get(`/vehicle-media/ad/${adId}`);
    return data;
  },

  addMedia: async (media: Omit<VehicleMedia, 'id'>): Promise<VehicleMedia> => {
    const { data } = await apiClient.post('/vehicle-media', media);
    return data;
  },

  deleteMedia: async (mediaId: string | number): Promise<void> => {
    await apiClient.delete(`/vehicle-media/${mediaId}`);
  },

  getFeatured: async (): Promise<VehicleAd[]> => {
    const { data } = await apiClient.get('/ads/featured');
    return data;
  },

  search: async (params: {
    q?: string;
    status?: string;
    country?: string;
    categoryId?: number;
    brandId?: number;
    modelId?: number;
    condition?: string;
    fuelType?: string;
    transmission?: string;
    yearMin?: number;
    yearMax?: number;
    priceMin?: number;
    priceMax?: number;
    page?: number;
    size?: number;
    sort?: string;
    dir?: string;
  } = {}) => {
    const { data } = await apiClient.get('/ads/search', { params });
    return data;
  },

  adminGetAds: async (params?: { status?: string; page?: number; q?: string }) => {
    const { data } = await apiClient.get('/admin/ads', { params });
    return data;
  },
};
