import { api } from "@/lib/api/client";
import { query } from "@/lib/api/query";
import { searchQuery } from "./params";
import type {
  Booking, Offer, OfferInput, OwnedStation, PendingStation, ReportReason, Review, ReviewPage, ReviewReport, Slot,
  StationDetail, StationInput, StationQuery, StationSearchResult, StationSummary, UploadTicket,
} from "./types";

export const stationsApi = {
  search: (params: StationQuery) => api<StationSearchResult>(`/api/v1/stations${searchQuery(params)}`, { auth: false }),
  /** Before approval, only its owner and staff get it (anyone else gets a 404). */
  get: (slug: string) => api<StationDetail>(`/api/v1/stations/${encodeURIComponent(slug)}`),

  // Owners
  mine: () => api<StationSummary[]>("/api/v1/stations/mine"),
  manage: (id: string) => api<OwnedStation>(`/api/v1/stations/${id}/manage`),
  create: (input: StationInput) => api<OwnedStation>("/api/v1/stations", { method: "POST", body: input }),
  update: (id: string, input: StationInput) => api<OwnedStation>(`/api/v1/stations/${id}`, { method: "PUT", body: input }),
  resubmit: (id: string) => api<OwnedStation>(`/api/v1/stations/${id}/resubmit`, { method: "POST" }),
  upload: (contentType: string, sizeBytes: number) =>
    api<UploadTicket>("/api/v1/stations/media", { method: "POST", body: { contentType, sizeBytes } }),
  offers: (id: string) => api<Offer[]>(`/api/v1/stations/${id}/offers`),
  createOffer: (id: string, input: OfferInput) =>
    api<Offer>(`/api/v1/stations/${id}/offers`, { method: "POST", body: input }),
  updateOffer: (id: string, offerId: string, input: OfferInput) =>
    api<Offer>(`/api/v1/stations/${id}/offers/${offerId}`, { method: "PUT", body: input }),
  deleteOffer: (id: string, offerId: string) => api<void>(`/api/v1/stations/${id}/offers/${offerId}`, { method: "DELETE" }),

  // Bookings
  slots: (id: string, date: string) => api<Slot[]>(`/api/v1/stations/${id}/slots${query({ date })}`, { auth: false }),
  /**
   * Asks for a time. The idempotency key is made once per request the customer means to send:
   * a retry or double click returns the same booking.
   */
  book: (id: string, idempotencyKey: string, body: { serviceKey?: string; startsAt: string; phone: string; note?: string }) =>
    api<Booking>(`/api/v1/stations/${id}/bookings`, { method: "POST", headers: { "Idempotency-Key": idempotencyKey }, body }),
  myBookings: () => api<Booking[]>("/api/v1/stations/bookings/mine"),
  cancelBooking: (bookingId: string) => api<Booking>(`/api/v1/stations/bookings/${bookingId}/cancel`, { method: "POST" }),
  stationBookings: (id: string, all = false) => api<Booking[]>(`/api/v1/stations/${id}/bookings${query({ all: all ? "true" : undefined })}`),
  accept: (id: string, bookingId: string, message?: string) =>
    api<Booking>(`/api/v1/stations/${id}/bookings/${bookingId}/accept`, { method: "POST", body: { message } }),
  decline: (id: string, bookingId: string, message?: string) =>
    api<Booking>(`/api/v1/stations/${id}/bookings/${bookingId}/decline`, { method: "POST", body: { message } }),

  // Reviews
  reviews: (slug: string, page = 0) => api<ReviewPage>(`/api/v1/stations/${encodeURIComponent(slug)}/reviews${query({ page })}`),
  writeReview: (id: string, rating: number, comment?: string) =>
    api<Review>(`/api/v1/stations/${id}/reviews/mine`, { method: "PUT", body: { rating, comment } }),
  deleteReview: (id: string) => api<void>(`/api/v1/stations/${id}/reviews/mine`, { method: "DELETE" }),
  reply: (id: string, reviewId: string, text: string) =>
    api<Review>(`/api/v1/stations/${id}/reviews/${reviewId}/reply`, { method: "PUT", body: { text } }),
  report: (reviewId: string, reason: ReportReason, note?: string) =>
    api<void>(`/api/v1/stations/reviews/${reviewId}/report`, { method: "POST", body: { reason, note } }),

  // Staff
  pending: () => api<PendingStation[]>("/api/v1/stations/admin/pending"),
  approve: (id: string) => api<OwnedStation>(`/api/v1/stations/admin/${id}/approve`, { method: "POST" }),
  reject: (id: string, reason: string) =>
    api<OwnedStation>(`/api/v1/stations/admin/${id}/reject`, { method: "POST", body: { reason } }),
  suspend: (id: string, reason: string) =>
    api<OwnedStation>(`/api/v1/stations/admin/${id}/suspend`, { method: "POST", body: { reason } }),
  reinstate: (id: string) => api<OwnedStation>(`/api/v1/stations/admin/${id}/reinstate`, { method: "POST" }),
  reports: () => api<ReviewReport[]>("/api/v1/stations/admin/reports"),
  hideReview: (reviewId: string) => api<void>(`/api/v1/stations/admin/reviews/${reviewId}/hide`, { method: "POST" }),
  dismissReport: (reportId: string) => api<void>(`/api/v1/stations/admin/reports/${reportId}/dismiss`, { method: "POST" }),
};
