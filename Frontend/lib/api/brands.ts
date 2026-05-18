import { apiClient } from './client';
import { VehicleBrand, VehicleModel } from '../types';

export const brandsApi = {
  getAll: async (): Promise<VehicleBrand[]> => {
    const { data } = await apiClient.get('/brands');
    return data;
  },

  getById: async (id: number): Promise<VehicleBrand> => {
    const { data } = await apiClient.get(`/brands/${id}`);
    return data;
  },

  create: async (brand: Omit<VehicleBrand, 'id'>): Promise<VehicleBrand> => {
    const { data } = await apiClient.post('/brands', brand);
    return data;
  },

  update: async (id: number, brand: Partial<VehicleBrand>): Promise<VehicleBrand> => {
    const { data } = await apiClient.put(`/brands/${id}`, brand);
    return data;
  },

  delete: async (id: number): Promise<void> => {
    await apiClient.delete(`/brands/${id}`);
  },
};

export const modelsApi = {
  getAll: async (): Promise<VehicleModel[]> => {
    const { data } = await apiClient.get('/models');
    return data;
  },

  getById: async (id: number): Promise<VehicleModel> => {
    const { data } = await apiClient.get(`/models/${id}`);
    return data;
  },

  getByBrand: async (brandId: number): Promise<VehicleModel[]> => {
    const { data } = await apiClient.get(`/models?brandId=${brandId}`);
    return data;
  },

  create: async (model: Omit<VehicleModel, 'id'>): Promise<VehicleModel> => {
    const { data } = await apiClient.post('/models', model);
    return data;
  },

  update: async (id: number, model: Partial<VehicleModel>): Promise<VehicleModel> => {
    const { data } = await apiClient.put(`/models/${id}`, model);
    return data;
  },

  delete: async (id: number): Promise<void> => {
    await apiClient.delete(`/models/${id}`);
  },
};
