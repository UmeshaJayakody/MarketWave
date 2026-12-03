import { api } from "@/lib/api/client";
import { query } from "@/lib/api/query";
import type { BusyDays, Review, ReviewPage } from "@/lib/rentals/types";
import { busQuery } from "./params";
import type {
  BusDetail, BusInput, BusQuery, BusSearchResult, BusSummary, Crew, CrewInput, OwnedBus, PendingBus, ReportReason, RequestDetail,
  TripDetail, TripInput, TripRequest, TripSummary, Trip,
} from "./types";

export const tripsApi = {
  // Anyone
  search: (params: BusQuery) => api<BusSearchResult>(`/api/v1/rentals/trip-buses${busQuery(params)}`, { auth: false }),
  /** Before approval, only its operator and staff get it (anyone else gets a 404). */
  bus: (slug: string) => api<BusDetail>(`/api/v1/rentals/trip-buses/${encodeURIComponent(slug)}`),
  busy: (busId: string, from: string, to: string) =>
    api<BusyDays[]>(`/api/v1/rentals/trip-buses/${busId}/busy${query({ from, to })}`, { auth: false }),
  reviews: (slug: string, page = 0) =>
    api<ReviewPage>(`/api/v1/rentals/trip-buses/${encodeURIComponent(slug)}/reviews${query({ page })}`),

  // Operators: crew and buses
  crew: () => api<Crew[]>("/api/v1/rentals/crew"),
  addCrew: (input: CrewInput) => api<Crew>("/api/v1/rentals/crew", { method: "POST", body: input }),
  updateCrew: (id: string, input: CrewInput) => api<Crew>(`/api/v1/rentals/crew/${id}`, { method: "PUT", body: input }),
  removeCrew: (id: string) => api<void>(`/api/v1/rentals/crew/${id}`, { method: "DELETE" }),
  myBuses: () => api<BusSummary[]>("/api/v1/rentals/trip-buses/mine"),
  manage: (id: string) => api<OwnedBus>(`/api/v1/rentals/trip-buses/${id}/manage`),
  create: (input: BusInput) => api<OwnedBus>("/api/v1/rentals/trip-buses", { method: "POST", body: input }),
  update: (id: string, input: BusInput) => api<OwnedBus>(`/api/v1/rentals/trip-buses/${id}`, { method: "PUT", body: input }),
  resubmit: (id: string) => api<OwnedBus>(`/api/v1/rentals/trip-buses/${id}/resubmit`, { method: "POST" }),
  pause: (id: string, paused: boolean) =>
    api<OwnedBus>(`/api/v1/rentals/trip-buses/${id}/${paused ? "pause" : "resume"}`, { method: "POST" }),

  // Travellers: trips
  trips: () => api<TripSummary[]>("/api/v1/rentals/trips"),
  trip: (id: string) => api<TripDetail>(`/api/v1/rentals/trips/${id}`),
  createTrip: (input: TripInput) => api<Trip>("/api/v1/rentals/trips", { method: "POST", body: input }),
  updateTrip: (id: string, input: TripInput) => api<Trip>(`/api/v1/rentals/trips/${id}`, { method: "PUT", body: input }),
  cancelTrip: (id: string) => api<Trip>(`/api/v1/rentals/trips/${id}/cancel`, { method: "POST" }),
  /**
   * Asks a bus for the trip. The idempotency key is made once per request the traveller means to
   * send: a retry or double click returns the same request.
   */
  ask: (tripId: string, busId: string, idempotencyKey: string, phone: string, message?: string) =>
    api<TripRequest>(`/api/v1/rentals/trips/${tripId}/requests${query({ busId })}`, {
      method: "POST", headers: { "Idempotency-Key": idempotencyKey }, body: { phone, message },
    }),
  confirm: (requestId: string) => api<TripRequest>(`/api/v1/rentals/trip-requests/${requestId}/confirm`, { method: "POST" }),
  withdraw: (requestId: string) => api<TripRequest>(`/api/v1/rentals/trip-requests/${requestId}/withdraw`, { method: "POST" }),
  review: (requestId: string, rating: number, comment?: string) =>
    api<Review>(`/api/v1/rentals/trip-requests/${requestId}/review`, { method: "PUT", body: { rating, comment } }),

  // Operators: requests
  inbox: (all = false) => api<TripRequest[]>(`/api/v1/rentals/trip-requests${query({ all: all ? "true" : undefined })}`),
  request: (requestId: string) => api<RequestDetail>(`/api/v1/rentals/trip-requests/${requestId}`),
  quote: (requestId: string, amount: number, note?: string, message?: string) =>
    api<TripRequest>(`/api/v1/rentals/trip-requests/${requestId}/quote`, { method: "POST", body: { amount, note, message } }),
  decline: (requestId: string, message?: string) =>
    api<TripRequest>(`/api/v1/rentals/trip-requests/${requestId}/decline`, { method: "POST", body: { message } }),
  complete: (requestId: string) => api<TripRequest>(`/api/v1/rentals/trip-requests/${requestId}/complete`, { method: "POST" }),
  reply: (reviewId: string, text: string) => api<Review>(`/api/v1/rentals/trip-reviews/${reviewId}/reply`, { method: "PUT", body: { text } }),
  report: (reviewId: string, reason: ReportReason, note?: string) =>
    api<void>(`/api/v1/rentals/trip-reviews/${reviewId}/report`, { method: "POST", body: { reason, note } }),

  // Staff
  pending: () => api<PendingBus[]>("/api/v1/rentals/admin/trip-buses/pending"),
  approve: (id: string) => api<OwnedBus>(`/api/v1/rentals/admin/trip-buses/${id}/approve`, { method: "POST" }),
  reject: (id: string, reason: string) =>
    api<OwnedBus>(`/api/v1/rentals/admin/trip-buses/${id}/reject`, { method: "POST", body: { reason } }),
  hideReview: (reviewId: string) => api<void>(`/api/v1/rentals/admin/reviews/${reviewId}/hide${query({ subject: "BUS" })}`, { method: "POST" }),
};
