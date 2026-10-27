import { api } from "@/lib/api/client";
import type {
  DealerPreorderAd, PreorderAd, PreorderDetail, PreorderSettingsInput, PreorderStats, Registration,
} from "./types";

export const preordersApi = {
  ad: (adId: string) => api<PreorderAd>(`/api/v1/preorders/ads/${adId}`, { auth: false }),
  /**
   * Registers for a pre-order. The idempotency key is made once per registration the buyer
   * means to send: a retry or double click returns the same registration instead of taking a
   * second place.
   */
  register: (idempotencyKey: string, body: { adId: string; phone: string; message?: string }) =>
    api<Registration>("/api/v1/preorders", { method: "POST", headers: { "Idempotency-Key": idempotencyKey }, body }),
  mine: () => api<Registration[]>("/api/v1/preorders/mine"),
  get: (id: string) => api<PreorderDetail>(`/api/v1/preorders/${id}`),
  cancel: (id: string, reason: string) =>
    api<PreorderDetail>(`/api/v1/preorders/${id}/cancel`, { method: "POST", body: { reason } }),
  post: (id: string, body: string) =>
    api<PreorderDetail>(`/api/v1/preorders/${id}/messages`, { method: "POST", body: { body } }),

  // Dealers
  dealerAds: () => api<DealerPreorderAd[]>("/api/v1/preorders/ads"),
  stats: () => api<PreorderStats>("/api/v1/preorders/stats"),
  changeSettings: (adId: string, settings: PreorderSettingsInput) =>
    api<PreorderAd>(`/api/v1/preorders/ads/${adId}/settings`, { method: "PUT", body: settings }),
  registrations: (adId: string) => api<Registration[]>(`/api/v1/preorders/ads/${adId}/registrations`),
  moveToStage: (adId: string, preorderIds: string[], stageKey: string, note?: string) =>
    api<{ count: number }>(`/api/v1/preorders/ads/${adId}/stage`, { method: "POST", body: { preorderIds, stageKey, note } }),
  /** To everyone still waiting, or only to the chosen people. */
  broadcast: (adId: string, body: string, preorderIds?: string[]) =>
    api<{ count: number }>(`/api/v1/preorders/ads/${adId}/broadcast`, { method: "POST", body: { body, preorderIds } }),
  recordDeposit: (id: string, deposit: { amount: number; reference?: string; paidOn: string }) =>
    api<PreorderDetail>(`/api/v1/preorders/${id}/deposit`, { method: "POST", body: deposit }),
  remove: (id: string, reason: string) =>
    api<PreorderDetail>(`/api/v1/preorders/${id}/remove`, { method: "POST", body: { reason } }),
};
