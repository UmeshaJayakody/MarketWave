import { api } from "@/lib/api/client";
import { query } from "@/lib/api/query";
import type {
  BlogPostView, DraftView, HandleCheck, MyStore, OpeningHours, PublishedSite, SiteDocument, Social, StoreCard,
  StoreDetails, TemplateView, UploadTicket, VersionView,
} from "./types";

export interface CreateStoreInput {
  name: string;
  handle: string;
  city?: string;
  phone: string;
  country?: string;
  templateId?: string;
}

export interface ProfileInput {
  name: string;
  tagline?: string;
  description?: string;
  logoUrl?: string;
  coverUrl?: string;
  phone?: string;
  whatsapp?: string;
  email?: string;
  address?: string;
  city?: string;
  country?: string;
  latitude?: number;
  longitude?: number;
  openingHours: OpeningHours[];
  social: Partial<Social>;
}

const ifMatch = (version: number) => ({ "If-Match": `"${version}"` });

export const storesApi = {
  directory: (q?: string, city?: string) => api<StoreCard[]>(`/api/v1/stores${query({ q, city })}`, { auth: false }),
  checkHandle: (handle: string) => api<HandleCheck>(`/api/v1/stores/handles/${encodeURIComponent(handle)}`, { auth: false }),
  create: (input: CreateStoreInput) => api<StoreDetails>("/api/v1/stores", { method: "POST", body: input }),
  mine: () => api<MyStore[]>("/api/v1/stores/mine"),
  details: (storeId: string) => api<StoreDetails>(`/api/v1/stores/${storeId}`),
  updateProfile: (storeId: string, input: ProfileInput) =>
    api<StoreDetails>(`/api/v1/stores/${storeId}`, { method: "PUT", body: input }),
  requestUpload: (storeId: string, contentType: string, sizeBytes: number) =>
    api<UploadTicket>(`/api/v1/stores/${storeId}/media`, { method: "POST", body: { contentType, sizeBytes } }),
};

export const siteApi = {
  draft: (storeId: string) => api<DraftView>(`/api/v1/stores/${storeId}/site`),
  save: (storeId: string, document: SiteDocument, version: number) =>
    api<DraftView>(`/api/v1/stores/${storeId}/site`, { method: "PUT", body: document, headers: ifMatch(version) }),
  publish: (storeId: string, note?: string) =>
    api<DraftView>(`/api/v1/stores/${storeId}/site/publish`, { method: "POST", body: { note } }),
  versions: (storeId: string) => api<VersionView[]>(`/api/v1/stores/${storeId}/site/versions`),
  restore: (storeId: string, versionId: string) =>
    api<DraftView>(`/api/v1/stores/${storeId}/site/versions/${versionId}/restore`, { method: "POST" }),
  applyTemplate: (storeId: string, templateId: string, version: number) =>
    api<DraftView>(`/api/v1/stores/${storeId}/site/template`, { method: "POST", body: { templateId }, headers: ifMatch(version) }),
  templates: () => api<TemplateView[]>("/api/v1/themes/templates", { auth: false }),
  published: (handle: string) => api<PublishedSite>(`/api/v1/sites/${handle}`, { auth: false }),
};

export interface PostInput {
  title: string;
  excerpt?: string;
  body: string;
  coverUrl?: string;
}

export const blogApi = {
  list: (storeId: string) => api<BlogPostView[]>(`/api/v1/stores/${storeId}/posts`),
  create: (storeId: string, input: PostInput) =>
    api<BlogPostView>(`/api/v1/stores/${storeId}/posts`, { method: "POST", body: input }),
  update: (storeId: string, postId: string, input: PostInput) =>
    api<BlogPostView>(`/api/v1/stores/${storeId}/posts/${postId}`, { method: "PUT", body: input }),
  publish: (storeId: string, postId: string, published: boolean) =>
    api<BlogPostView>(`/api/v1/stores/${storeId}/posts/${postId}/${published ? "publish" : "unpublish"}`, { method: "POST" }),
  remove: (storeId: string, postId: string) => api<void>(`/api/v1/stores/${storeId}/posts/${postId}`, { method: "DELETE" }),
};

/** PUT a file to a presigned upload URL, reporting progress (fetch cannot). */
export function uploadFile(ticket: UploadTicket, file: File, onProgress?: (fraction: number) => void): Promise<void> {
  return new Promise((resolve, reject) => {
    const request = new XMLHttpRequest();
    request.open("PUT", ticket.uploadUrl);
    for (const [name, value] of Object.entries(ticket.headers)) request.setRequestHeader(name, value);
    request.upload.onprogress = (event) => {
      if (event.lengthComputable) onProgress?.(event.loaded / event.total);
    };
    request.onload = () => (request.status >= 200 && request.status < 300 ? resolve() : reject(new Error(`Upload failed (${request.status})`)));
    request.onerror = () => reject(new Error("Upload failed. Check your connection."));
    request.send(file);
  });
}
