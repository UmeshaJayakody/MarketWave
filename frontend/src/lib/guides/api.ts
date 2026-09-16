import { api } from "@/lib/api/client";
import type { UploadTicket } from "@/lib/sites/types";
import type { GuideCategory, GuideView } from "./types";

export type GuideInput = {
  title: string;
  excerpt?: string;
  body: string;
  coverUrl?: string;
  category: GuideCategory;
  brandSlug?: string;
  modelSlug?: string;
  byline?: string;
  featured: boolean;
};

const ADMIN = "/api/v1/blog/admin/guides";

/** Staff (moderators and admins) writing Reviews & guides. */
export const guidesAdminApi = {
  list: () => api<GuideView[]>(ADMIN),
  get: (id: string) => api<GuideView>(`${ADMIN}/${id}`),
  create: (input: GuideInput) => api<GuideView>(ADMIN, { method: "POST", body: input }),
  /** With the version that was loaded: someone else's save since then is a 409. */
  update: (id: string, input: GuideInput, version: number) =>
    api<GuideView>(`${ADMIN}/${id}`, { method: "PUT", body: { ...input, version } }),
  publish: (id: string, published: boolean) =>
    api<GuideView>(`${ADMIN}/${id}/${published ? "publish" : "unpublish"}`, { method: "POST" }),
  remove: (id: string) => api<void>(`${ADMIN}/${id}`, { method: "DELETE" }),
  requestCover: (contentType: string, sizeBytes: number) =>
    api<UploadTicket>(`${ADMIN}/media`, { method: "POST", body: { contentType, sizeBytes } }),
};

export const guideKeys = {
  all: ["guides", "admin"] as const,
  one: (id: string) => ["guides", "admin", id] as const,
};
