import { api } from "@/lib/api/client";
import { query } from "@/lib/api/query";
import type {
  AdCard, AdDetail, AdStatus, ModerationQueueItem, OwnerAd, Page, Photo, PhotoViewName, Report, SaveAdInput, Taxonomy,
  UploadTicket, VehicleModel,
} from "./types";

export interface AdFilters {
  q?: string;
  categoryId?: number;
  brandId?: number;
  modelId?: number;
  bodyTypeId?: number;
  yearMin?: number;
  yearMax?: number;
  priceMin?: number;
  priceMax?: number;
  mileageMax?: number;
  fuelType?: string;
  transmission?: string;
  condition?: string;
  country?: string;
  city?: string;
  storeId?: string;
  sellerId?: string;
  sort?: string;
}

const ifMatch = (version: number) => ({ "If-Match": `"${version}"` });

export const listingsApi = {
  taxonomy: () => api<Taxonomy>("/api/v1/taxonomy", { auth: false }),
  models: (brandId: number) => api<VehicleModel[]>(`/api/v1/taxonomy/brands/${brandId}/models`, { auth: false }),

  search: (filters: AdFilters, cursor?: string | null, limit = 24) =>
    api<Page<AdCard>>(`/api/v1/ads${query({ ...filters, cursor, limit })}`),
  latest: (country?: string, limit = 12) => api<AdCard[]>(`/api/v1/ads/latest${query({ country, limit })}`),
  detail: (idOrSlug: string) => api<AdDetail>(`/api/v1/ads/${encodeURIComponent(idOrSlug)}`),
  recordView: (adId: string) => api<void>(`/api/v1/ads/${adId}/views`, { method: "POST" }),

  mine: (status?: AdStatus, cursor?: string | null, limit = 20) => api<Page<OwnerAd>>(`/api/v1/ads/mine${query({ status, cursor, limit })}`),
  liked: (limit = 200) => api<AdCard[]>(`/api/v1/ads/liked${query({ limit })}`),
  manage: (adId: string) => api<OwnerAd>(`/api/v1/ads/${adId}/manage`),
  create: (input: SaveAdInput) => api<OwnerAd>("/api/v1/ads", { method: "POST", body: input }),
  /** A first draft of the description from the vehicle's details (AI when available, else a template). */
  draftDescription: (input: SaveAdInput) =>
    api<{ text: string; source: "AI" | "TEMPLATE" }>("/api/v1/ads/assist/description", {
      method: "POST",
      body: {
        brandId: input.brandId, modelId: input.modelId, bodyTypeId: input.bodyTypeId, year: input.manufactureYear,
        mileageKm: input.mileageKm, fuelType: input.fuelType, transmission: input.transmission, condition: input.condition,
        color: input.color, engineCc: input.engineCc, features: input.features, city: input.city,
      },
    }),
  update: (adId: string, input: SaveAdInput, version: number) =>
    api<OwnerAd>(`/api/v1/ads/${adId}`, { method: "PUT", body: input, headers: ifMatch(version) }),
  submit: (adId: string) => api<OwnerAd>(`/api/v1/ads/${adId}/submit`, { method: "POST" }),
  withdraw: (adId: string) => api<OwnerAd>(`/api/v1/ads/${adId}/withdraw`, { method: "POST" }),
  pause: (adId: string) => api<OwnerAd>(`/api/v1/ads/${adId}/pause`, { method: "POST" }),
  reactivate: (adId: string) => api<OwnerAd>(`/api/v1/ads/${adId}/reactivate`, { method: "POST" }),
  markSold: (adId: string) => api<OwnerAd>(`/api/v1/ads/${adId}/sold`, { method: "POST" }),
  remove: (adId: string) => api<void>(`/api/v1/ads/${adId}`, { method: "DELETE" }),

  like: (adId: string) => api<{ liked: boolean; likeCount: number }>(`/api/v1/ads/${adId}/like`, { method: "PUT" }),
  unlike: (adId: string) => api<{ liked: boolean; likeCount: number }>(`/api/v1/ads/${adId}/like`, { method: "DELETE" }),
  report: (adId: string, reason: string, details?: string) =>
    api<void>(`/api/v1/ads/${adId}/reports`, { method: "POST", body: { reason, details } }),

  requestUpload: (adId: string, view: PhotoViewName, contentType: string, sizeBytes: number) =>
    api<UploadTicket>(`/api/v1/ads/${adId}/photos`, { method: "POST", body: { view, contentType, sizeBytes } }),
  completeUpload: (adId: string, photoId: string) =>
    api<Photo>(`/api/v1/ads/${adId}/photos/${photoId}/complete`, { method: "POST" }),
  changePhotoView: (adId: string, photoId: string, view: PhotoViewName) =>
    api<Photo>(`/api/v1/ads/${adId}/photos/${photoId}`, { method: "PATCH", body: { view } }),
  reorderPhotos: (adId: string, photoIds: string[]) =>
    api<Photo[]>(`/api/v1/ads/${adId}/photos/order`, { method: "PUT", body: { photoIds } }),
  deletePhoto: (adId: string, photoId: string) => api<void>(`/api/v1/ads/${adId}/photos/${photoId}`, { method: "DELETE" }),
};

export const moderationApi = {
  queue: (cursor?: string | null) => api<Page<ModerationQueueItem>>(`/api/v1/moderation/ads${query({ cursor })}`),
  approve: (adId: string) => api<OwnerAd>(`/api/v1/moderation/ads/${adId}/approve`, { method: "POST" }),
  reject: (adId: string, reason: string) =>
    api<OwnerAd>(`/api/v1/moderation/ads/${adId}/reject`, { method: "POST", body: { reason } }),
  remove: (adId: string, reason: string) =>
    api<OwnerAd>(`/api/v1/moderation/ads/${adId}/remove`, { method: "POST", body: { reason } }),
  reports: () => api<Report[]>("/api/v1/moderation/reports"),
  closeReport: (reportId: string, actionTaken: boolean, resolution?: string) =>
    api<void>(`/api/v1/moderation/reports/${reportId}/close`, { method: "POST", body: { actionTaken, resolution } }),
};

/**
 * Uploads one file straight to object storage with the presigned URL. XMLHttpRequest
 * (rather than fetch) because it reports upload progress.
 */
export function uploadToStorage(ticket: UploadTicket, file: File, onProgress: (fraction: number) => void): Promise<void> {
  return new Promise((resolve, reject) => {
    const request = new XMLHttpRequest();
    request.open("PUT", ticket.uploadUrl);
    for (const [name, value] of Object.entries(ticket.headers)) request.setRequestHeader(name, value);
    request.upload.onprogress = (event) => {
      if (event.lengthComputable) onProgress(event.loaded / event.total);
    };
    request.onload = () => (request.status >= 200 && request.status < 300 ? resolve() : reject(new Error(`Upload failed (${request.status})`)));
    request.onerror = () => reject(new Error("Upload failed. Check your connection."));
    request.send(file);
  });
}
