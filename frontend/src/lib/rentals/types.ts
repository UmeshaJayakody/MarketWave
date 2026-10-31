/** Vehicle rentals (rental-service). */

import type { BusCard } from "@/lib/trips/types";

export type VehicleCategory = "CAR" | "SUV" | "VAN" | "PICKUP" | "MOTORCYCLE" | "THREE_WHEELER" | "BUS" | "LORRY";
export type Transmission = "AUTOMATIC" | "MANUAL";
export type Fuel = "PETROL" | "DIESEL" | "HYBRID" | "ELECTRIC";
export type DriverOption = "SELF_DRIVE" | "WITH_DRIVER" | "EITHER";
export type HostKind = "BUSINESS" | "INDIVIDUAL";
export type VehicleStatus = "PENDING" | "APPROVED" | "REJECTED" | "SUSPENDED" | "PAUSED";
export type BookingStatus = "REQUESTED" | "ACCEPTED" | "DECLINED" | "CANCELLED" | "COMPLETED";
export type ReportReason = "SPAM" | "OFFENSIVE" | "FALSE" | "OTHER";

/** An owner as renters see them. */
export interface Host {
  id: string;
  slug: string;
  name: string;
  kind: HostKind;
  about: string | null;
  logoUrl: string | null;
  coverUrl: string | null;
  phone: string;
  whatsapp: string | null;
  email: string | null;
  city: string;
  latitude: number;
  longitude: number;
  ratingAverage: number | null;
  ratingCount: number;
  memberSince: string;
}

/** The owner's own profile, to edit. */
export interface OwnedHost {
  id: string;
  slug: string;
  name: string;
  kind: HostKind;
  about: string | null;
  logoUrl: string | null;
  coverUrl: string | null;
  phone: string;
  whatsapp: string | null;
  email: string | null;
  address: string | null;
  city: string;
  latitude: number;
  longitude: number;
  ratingAverage: number | null;
  ratingCount: number;
  version: number;
}

export interface HostInput {
  name: string;
  kind: HostKind;
  about?: string;
  logoUrl?: string | null;
  coverUrl?: string | null;
  phone: string;
  whatsapp?: string;
  email?: string;
  address?: string;
  city: string;
  latitude: number;
  longitude: number;
  version?: number;
}

export interface HostCard {
  id: string;
  slug: string;
  name: string;
  kind: HostKind;
  logoUrl: string | null;
  coverUrl: string | null;
  city: string;
  ratingAverage: number | null;
  ratingCount: number;
  vehicles: number;
  /** Trip buses (the trip planner). */
  buses: number;
}

export interface HostDirectory {
  items: HostCard[];
  page: number;
  hasMore: boolean;
}

export interface HostPage {
  host: Host;
  vehicles: VehicleCard[];
  /** Their trip buses, each with its driver and conductor. */
  buses: BusCard[];
  /** The latest reviews of their vehicles and buses. */
  reviews: Review[];
}

/** A vehicle in search results, on the map and on its owner's page. */
export interface VehicleCard {
  id: string;
  slug: string;
  title: string;
  category: VehicleCategory;
  make: string;
  model: string;
  year: number;
  transmission: Transmission;
  fuel: Fuel;
  seats: number;
  airConditioned: boolean;
  imageUrl: string | null;
  city: string;
  latitude: number;
  longitude: number;
  distanceKm: number | null;
  dailyRate: number;
  driverOption: DriverOption;
  driverDailyRate: number | null;
  ratingAverage: number | null;
  ratingCount: number;
  hostName: string;
  hostSlug: string;
}

export interface SearchResult {
  items: VehicleCard[];
  page: number;
  hasMore: boolean;
}

export interface Rating {
  average: number | null;
  count: number;
  stars: Record<string, number>;
}

/** A vehicle's public page. */
export interface VehicleDetail {
  id: string;
  slug: string;
  title: string;
  category: VehicleCategory;
  make: string;
  model: string;
  year: number;
  transmission: Transmission;
  fuel: Fuel;
  seats: number;
  luggage: number | null;
  airConditioned: boolean;
  features: string[];
  photos: string[];
  description: string | null;
  city: string;
  latitude: number;
  longitude: number;
  dailyRate: number;
  weeklyRate: number | null;
  kmPerDay: number | null;
  extraKmRate: number | null;
  deposit: number | null;
  driverOption: DriverOption;
  driverDailyRate: number | null;
  minAge: number | null;
  licenceYears: number | null;
  rules: string | null;
  minDays: number;
  maxDays: number;
  status: VehicleStatus;
  rating: Rating;
  host: Host;
  ownerId: string;
}

/** The owner's view of a vehicle, to edit. */
export interface OwnedVehicle extends Omit<VehicleDetail, "rating" | "host" | "ownerId"> {
  statusReason: string | null;
  ratingAverage: number | null;
  ratingCount: number;
  submittedAt: string | null;
  approvedAt: string | null;
  version: number;
}

export interface VehicleInput {
  title: string;
  category: VehicleCategory;
  make: string;
  model: string;
  year: number;
  transmission: Transmission;
  fuel: Fuel;
  seats: number;
  luggage?: number | null;
  airConditioned: boolean;
  features: string[];
  photos: string[];
  description?: string;
  city: string;
  latitude: number;
  longitude: number;
  dailyRate: number;
  weeklyRate?: number | null;
  kmPerDay?: number | null;
  extraKmRate?: number | null;
  deposit?: number | null;
  driverOption: DriverOption;
  driverDailyRate?: number | null;
  minAge?: number | null;
  licenceYears?: number | null;
  rules?: string;
  minDays: number;
  maxDays: number;
  version?: number;
}

/** One of the owner's vehicles in their list. */
export interface VehicleSummary {
  id: string;
  slug: string;
  title: string;
  category: VehicleCategory;
  imageUrl: string | null;
  dailyRate: number;
  status: VehicleStatus;
  statusReason: string | null;
  ratingAverage: number | null;
  ratingCount: number;
  waitingRequests: number;
}

export interface Quote {
  startsOn: string;
  endsOn: string;
  withDriver: boolean;
  days: number;
  vehicleAmount: number;
  driverAmount: number;
  total: number;
  deposit: number | null;
  kmIncluded: number | null;
}

/** Days the vehicle is taken, both included. */
export interface BusyDays {
  from: string;
  to: string;
  reason: string;
}

export interface Block {
  id: string;
  startsOn: string;
  endsOn: string;
  note: string | null;
}

/** One booking, for its renter or the vehicle's owner. */
export interface Booking {
  id: string;
  vehicleId: string;
  vehicleTitle: string;
  vehicleSlug: string;
  vehicleImageUrl: string | null;
  hostName: string;
  hostPhone: string;
  ownerId: string;
  renterId: string;
  renterName: string;
  renterPhone: string;
  renterEmail: string | null;
  startsOn: string;
  endsOn: string;
  pickupTime: string;
  returnTime: string;
  withDriver: boolean;
  pickupPlace: string | null;
  message: string | null;
  days: number;
  vehicleAmount: number;
  driverAmount: number;
  total: number;
  deposit: number | null;
  status: BookingStatus;
  ownerMessage: string | null;
  depositPaid: number | null;
  depositReference: string | null;
  depositPaidOn: string | null;
  reviewable: boolean;
  reviewId: string | null;
  createdAt: string;
}

export interface BookingInput {
  startsOn: string;
  endsOn: string;
  pickupMinute: number;
  returnMinute: number;
  withDriver: boolean;
  phone: string;
  pickupPlace?: string;
  message?: string;
}

export interface Review {
  id: string;
  authorName: string;
  rating: number;
  comment: string | null;
  reply: string | null;
  repliedAt: string | null;
  createdAt: string;
  vehicleTitle: string | null;
  mine: boolean;
}

export interface ReviewPage {
  items: Review[];
  page: number;
  hasMore: boolean;
}

export interface PendingVehicle {
  id: string;
  slug: string;
  title: string;
  category: VehicleCategory;
  make: string;
  model: string;
  year: number;
  city: string;
  imageUrl: string | null;
  dailyRate: number;
  driverOption: DriverOption;
  hostName: string;
  hostPhone: string;
  ownerId: string;
  submittedAt: string | null;
}

export interface ReviewReport {
  id: string;
  reviewId: string;
  vehicleTitle: string;
  vehicleSlug: string;
  authorName: string;
  rating: number;
  comment: string | null;
  reason: ReportReason;
  note: string | null;
  createdAt: string;
  /** BUS: a trip bus's review (then the title and slug are the bus's). */
  subject: "VEHICLE" | "BUS";
}

export interface UploadTicket {
  uploadUrl: string;
  headers: Record<string, string>;
  publicUrl: string;
  expiresAt: string;
}

/** What rental-service's search is asked. */
export interface RentalQuery {
  lat?: number;
  lng?: number;
  radiusKm?: number;
  category?: VehicleCategory;
  from?: string;
  to?: string;
  driver?: "SELF_DRIVE" | "WITH_DRIVER";
  seats?: number;
  transmission?: Transmission;
  maxRate?: number;
  q?: string;
  sort?: "distance" | "price" | "rating";
  page?: number;
  size?: number;
}
