import { api } from "@/lib/api/client";
import { query } from "@/lib/api/query";
import type { WantedMatch, WantedRequest } from "./types";

export const wantedApi = {
  board: (category?: string) => api<WantedRequest[]>(`/api/v1/wanted${query({ category })}`),
  get: (id: string) => api<WantedRequest>(`/api/v1/wanted/${id}`),
  mine: () => api<WantedRequest[]>("/api/v1/wanted/mine"),
  /** filters are /vehicles parameters: body, fuel, priceMax, yearMin, near... */
  post: (title: string, description: string, filters: Record<string, string>) =>
    api<WantedRequest>("/api/v1/wanted", { method: "POST", body: { title, description, filters } }),
  matches: (id: string) => api<WantedMatch[]>(`/api/v1/wanted/${id}/matches`),
  close: (id: string) => api<WantedRequest>(`/api/v1/wanted/${id}/close`, { method: "POST" }),
  offer: (id: string, adId: string, message: string) =>
    api<WantedMatch>(`/api/v1/wanted/${id}/offers`, { method: "POST", body: { adId, message } }),
};
