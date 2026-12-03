import { api } from "@/lib/api/client";
import { query } from "@/lib/api/query";
import type { Comparison, PopularComparison, ReportReason, WriteUpState } from "./types";

const pair = (left: string, right: string) => `/api/v1/compare/${encodeURIComponent(left)}/${encodeURIComponent(right)}`;

export const compareApi = {
  /** The facts, differences and where the write-up stands. DIFFERENT_TYPES (422) for a car and a bike. */
  get: (left: string, right: string) => api<Comparison>(pair(left, right), { auth: false }),
  /** Starts the AI write-up when it isn't written for the ads as they are now; anyone may ask (limited per visitor). */
  start: (left: string, right: string) => api<WriteUpState>(`${pair(left, right)}/write-up`, { method: "POST", auth: false }),
  report: (left: string, right: string, reason: ReportReason) =>
    api<void>(`${pair(left, right)}/report`, { method: "POST", body: { reason } }),
  popular: (limit = 6) => api<PopularComparison[]>(`/api/v1/compare/popular${query({ limit })}`, { auth: false }),
};
