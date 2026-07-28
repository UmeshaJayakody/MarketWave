import { api } from "@/lib/api/client";
import { query } from "@/lib/api/query";
import type { NewPreorder, Preorder, PreorderDetail, PreorderSetting, PreorderStatus } from "./types";

export const preordersApi = {
  setting: (adId: string) => api<PreorderSetting>(`/api/v1/preorders/settings/${adId}`, { auth: false }),
  changeSetting: (adId: string, enabled: boolean, note: string) =>
    api<PreorderSetting>(`/api/v1/preorders/settings/${adId}`, { method: "PUT", body: { enabled, note } }),
  /**
   * Reserves a vehicle. The idempotency key is made once per reservation the buyer means to
   * send: a retry or double click returns the same reservation instead of a second one.
   */
  create: (idempotencyKey: string, preorder: NewPreorder) =>
    api<Preorder>("/api/v1/preorders", { method: "POST", headers: { "Idempotency-Key": idempotencyKey }, body: preorder }),
  mine: () => api<Preorder[]>("/api/v1/preorders/mine"),
  inbox: (status?: PreorderStatus) => api<Preorder[]>(`/api/v1/preorders/inbox${query({ status })}`),
  get: (id: string) => api<PreorderDetail>(`/api/v1/preorders/${id}`),
  move: (id: string, status: PreorderStatus) =>
    api<PreorderDetail>(`/api/v1/preorders/${id}/status`, { method: "POST", body: { status } }),
  post: (id: string, body: string) =>
    api<PreorderDetail>(`/api/v1/preorders/${id}/messages`, { method: "POST", body: { body } }),
};
