import { api } from "@/lib/api/client";
import { query } from "@/lib/api/query";
import type { City, Facets, SavedSearch, SearchResult, Suggestion, Understanding } from "./types";

export const searchApi = {
  search: (params: Record<string, string>, cursor?: string | null, limit = 24) =>
    api<SearchResult>(`/api/v1/search/ads${query({ ...params, cursor, limit })}`, { auth: false }),
  facets: (params: Record<string, string>) => api<Facets>(`/api/v1/search/facets${query(params)}`, { auth: false }),
  /** "family SUV under 8 million near Kandy" as filters. */
  understand: (q: string) => api<Understanding>(`/api/v1/search/understand${query({ q })}`, { auth: false }),
  suggest: (q: string, signal?: AbortSignal) =>
    api<{ items: Suggestion[] }>(`/api/v1/search/suggest${query({ q })}`, { auth: false, signal }),
  cities: (q: string, signal?: AbortSignal) =>
    api<City[]>(`/api/v1/search/cities${query({ q })}`, { auth: false, signal }),
  nearestCity: (lat: number, lng: number) =>
    api<City>(`/api/v1/search/cities/nearest${query({ lat, lng })}`, { auth: false }),
};

export const savedSearchApi = {
  list: () => api<SavedSearch[]>("/api/v1/saved-searches"),
  save: (name: string, filters: Record<string, string>, alertsEnabled = true) =>
    api<SavedSearch>("/api/v1/saved-searches", { method: "POST", body: { name, filters, alertsEnabled } }),
  update: (id: string, change: { name?: string; alertsEnabled?: boolean }) =>
    api<SavedSearch>(`/api/v1/saved-searches/${id}`, { method: "PATCH", body: change }),
  remove: (id: string) => api<void>(`/api/v1/saved-searches/${id}`, { method: "DELETE" }),
};
