import { api } from "@/lib/api/client";
import { query } from "@/lib/api/query";
import { rentalQuery } from "./params";
import type {
  Block, Booking, BookingInput, BusyDays, HostDirectory, HostInput, HostPage, OwnedHost, OwnedVehicle, PendingVehicle, Quote,
  RentalQuery, ReportReason, Review, ReviewPage, ReviewReport, SearchResult, UploadTicket, VehicleDetail, VehicleInput,
  VehicleSummary,
} from "./types";

export const rentalsApi = {
  search: (params: RentalQuery) => api<SearchResult>(`/api/v1/rentals/vehicles${rentalQuery(params)}`, { auth: false }),
  /** Before approval, only its owner and staff get it (anyone else gets a 404). */
  vehicle: (slug: string) => api<VehicleDetail>(`/api/v1/rentals/vehicles/${encodeURIComponent(slug)}`),
  busy: (id: string, from: string, to: string) =>
    api<BusyDays[]>(`/api/v1/rentals/vehicles/${id}/busy${query({ from, to })}`, { auth: false }),
  quote: (id: string, from: string, to: string, withDriver: boolean) =>
    api<Quote>(`/api/v1/rentals/vehicles/${id}/quote${query({ from, to, withDriver: String(withDriver) })}`, { auth: false }),
  owners: (city?: string, page = 0) => api<HostDirectory>(`/api/v1/rentals/owners${query({ city, page })}`, { auth: false }),
  owner: (slug: string) => api<HostPage>(`/api/v1/rentals/owners/${encodeURIComponent(slug)}`, { auth: false }),
  reviews: (slug: string, page = 0) =>
    api<ReviewPage>(`/api/v1/rentals/vehicles/${encodeURIComponent(slug)}/reviews${query({ page })}`),

  // Owners
  /** null until the person makes their profile (204). */
  myHost: async () => (await api<OwnedHost | undefined>("/api/v1/rentals/host")) ?? null,
  saveHost: (input: HostInput) => api<OwnedHost>("/api/v1/rentals/host", { method: "PUT", body: input }),
  upload: (contentType: string, sizeBytes: number) =>
    api<UploadTicket>("/api/v1/rentals/media", { method: "POST", body: { contentType, sizeBytes } }),
  myVehicles: () => api<VehicleSummary[]>("/api/v1/rentals/vehicles/mine"),
  manage: (id: string) => api<OwnedVehicle>(`/api/v1/rentals/vehicles/${id}/manage`),
  create: (input: VehicleInput) => api<OwnedVehicle>("/api/v1/rentals/vehicles", { method: "POST", body: input }),
  update: (id: string, input: VehicleInput) => api<OwnedVehicle>(`/api/v1/rentals/vehicles/${id}`, { method: "PUT", body: input }),
  resubmit: (id: string) => api<OwnedVehicle>(`/api/v1/rentals/vehicles/${id}/resubmit`, { method: "POST" }),
  pause: (id: string, paused: boolean) =>
    api<OwnedVehicle>(`/api/v1/rentals/vehicles/${id}/${paused ? "pause" : "resume"}`, { method: "POST" }),
  blocks: (id: string) => api<Block[]>(`/api/v1/rentals/vehicles/${id}/blocks`),
  block: (id: string, startsOn: string, endsOn: string, note?: string) =>
    api<Block>(`/api/v1/rentals/vehicles/${id}/blocks`, { method: "POST", body: { startsOn, endsOn, note } }),
  unblock: (id: string, blockId: string) => api<void>(`/api/v1/rentals/vehicles/${id}/blocks/${blockId}`, { method: "DELETE" }),

  // Bookings
  /**
   * Asks for days. The idempotency key is made once per request the renter means to send:
   * a retry or double click returns the same booking.
   */
  book: (id: string, idempotencyKey: string, input: BookingInput) =>
    api<Booking>(`/api/v1/rentals/vehicles/${id}/bookings`, { method: "POST", headers: { "Idempotency-Key": idempotencyKey }, body: input }),
  myBookings: () => api<Booking[]>("/api/v1/rentals/bookings/mine"),
  hosting: (all = false, vehicleId?: string) =>
    api<Booking[]>(`/api/v1/rentals/bookings/hosting${query({ all: all ? "true" : undefined, vehicleId })}`),
  cancel: (bookingId: string) => api<Booking>(`/api/v1/rentals/bookings/${bookingId}/cancel`, { method: "POST" }),
  accept: (bookingId: string, message?: string) =>
    api<Booking>(`/api/v1/rentals/bookings/${bookingId}/accept`, { method: "POST", body: { message } }),
  decline: (bookingId: string, message?: string) =>
    api<Booking>(`/api/v1/rentals/bookings/${bookingId}/decline`, { method: "POST", body: { message } }),
  deposit: (bookingId: string, amount: number, reference: string | undefined, paidOn: string) =>
    api<Booking>(`/api/v1/rentals/bookings/${bookingId}/deposit`, { method: "POST", body: { amount, reference, paidOn } }),
  complete: (bookingId: string) => api<Booking>(`/api/v1/rentals/bookings/${bookingId}/complete`, { method: "POST" }),
  review: (bookingId: string, rating: number, comment?: string) =>
    api<Review>(`/api/v1/rentals/bookings/${bookingId}/review`, { method: "PUT", body: { rating, comment } }),
  reply: (reviewId: string, text: string) => api<Review>(`/api/v1/rentals/reviews/${reviewId}/reply`, { method: "PUT", body: { text } }),
  report: (reviewId: string, reason: ReportReason, note?: string) =>
    api<void>(`/api/v1/rentals/reviews/${reviewId}/report`, { method: "POST", body: { reason, note } }),

  // Staff
  pending: () => api<PendingVehicle[]>("/api/v1/rentals/admin/pending"),
  approve: (id: string) => api<OwnedVehicle>(`/api/v1/rentals/admin/${id}/approve`, { method: "POST" }),
  reject: (id: string, reason: string) => api<OwnedVehicle>(`/api/v1/rentals/admin/${id}/reject`, { method: "POST", body: { reason } }),
  reports: () => api<ReviewReport[]>("/api/v1/rentals/admin/reports"),
  hideReview: (reviewId: string) => api<void>(`/api/v1/rentals/admin/reviews/${reviewId}/hide`, { method: "POST" }),
  dismissReport: (reportId: string) => api<void>(`/api/v1/rentals/admin/reports/${reportId}/dismiss`, { method: "POST" }),
};
