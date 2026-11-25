/** Service, wash and EV charging stations (station-service). */

export type StationType = "SERVICE" | "WASH" | "CHARGING";
export type Connector = "CCS2" | "TYPE2" | "CHADEMO" | "GBT" | "TYPE1";
export type StationStatus = "PENDING" | "APPROVED" | "REJECTED" | "SUSPENDED";
export type Day = "MON" | "TUE" | "WED" | "THU" | "FRI" | "SAT" | "SUN";
export type BookingStatus = "REQUESTED" | "ACCEPTED" | "DECLINED" | "CANCELLED";
export type ReportReason = "SPAM" | "OFFENSIVE" | "FALSE" | "OTHER";

/** A station in the finder's list and on its map. */
export interface StationCard {
  id: string;
  slug: string;
  name: string;
  types: StationType[];
  city: string;
  coverUrl: string | null;
  logoUrl: string | null;
  latitude: number;
  longitude: number;
  /** Null when the search had no point to measure from. */
  distanceKm: number | null;
  ratingAverage: number | null;
  ratingCount: number;
  openNow: boolean;
  hasOffer: boolean;
  connectors: Connector[];
  maxPowerKw: number | null;
}

export interface StationSearchResult {
  items: StationCard[];
  page: number;
  hasMore: boolean;
}

export interface ServiceItem {
  key: string;
  name: string;
  description: string | null;
  /** Null: "ask" (the price depends on the vehicle). */
  price: number | null;
  minutes: number | null;
}

export interface Charger {
  connector: Connector;
  powerKw: number;
  howMany: number;
}

/** Times as "08:30", in Sri Lanka time. A day with no entry is closed. */
export interface Hours {
  day: Day;
  opens: string;
  closes: string;
}

export interface Offer {
  id: string;
  title: string;
  description: string | null;
  priceLabel: string | null;
  imageUrl: string | null;
  startsOn: string;
  endsOn: string;
  active: boolean;
}

export interface Rating {
  average: number | null;
  count: number;
  /** How many reviews give 1..5 stars, keyed "1".."5". */
  stars: Record<string, number>;
}

/** A station's public page. */
export interface StationDetail {
  id: string;
  slug: string;
  name: string;
  description: string | null;
  types: StationType[];
  phone: string;
  whatsapp: string | null;
  address: string;
  city: string;
  latitude: number;
  longitude: number;
  logoUrl: string | null;
  coverUrl: string | null;
  photos: string[];
  services: ServiceItem[];
  chargers: Charger[];
  hours: Hours[];
  openNow: boolean;
  bookingsOpen: boolean;
  slotMinutes: number;
  rating: Rating;
  offers: Offer[];
  ownerId: string;
}

/** The owner's view of their station: everything they can edit, and where it stands. */
export interface OwnedStation {
  id: string;
  slug: string;
  name: string;
  description: string | null;
  types: StationType[];
  phone: string;
  whatsapp: string | null;
  address: string;
  city: string;
  latitude: number;
  longitude: number;
  logoUrl: string | null;
  coverUrl: string | null;
  photos: string[];
  services: ServiceItem[];
  chargers: Charger[];
  hours: Hours[];
  bays: number;
  bookingsOpen: boolean;
  slotMinutes: number;
  status: StationStatus;
  statusReason: string | null;
  ratingAverage: number | null;
  ratingCount: number;
  submittedAt: string | null;
  approvedAt: string | null;
  version: number;
}

/** One of the owner's stations in their list. */
export interface StationSummary {
  id: string;
  slug: string;
  name: string;
  city: string;
  types: StationType[];
  status: StationStatus;
  statusReason: string | null;
  ratingAverage: number | null;
  ratingCount: number;
  waitingBookings: number;
}

/** What the owner sends to create or edit a station. */
export interface StationInput {
  name: string;
  description?: string;
  types: StationType[];
  phone: string;
  whatsapp?: string;
  address: string;
  city: string;
  latitude: number;
  longitude: number;
  logoUrl?: string | null;
  coverUrl?: string | null;
  photos: string[];
  services: { key?: string; name: string; description?: string; price?: number | null; minutes?: number | null }[];
  chargers: Charger[];
  hours: Hours[];
  bays: number;
  bookingsOpen: boolean;
  slotMinutes: number;
  /** On an edit: the version the owner started from. */
  version?: number;
}

export interface OfferInput {
  title: string;
  description?: string;
  priceLabel?: string;
  imageUrl?: string | null;
  startsOn: string;
  endsOn: string;
}

export interface Review {
  id: string;
  authorName: string;
  rating: number;
  comment: string | null;
  reply: string | null;
  repliedAt: string | null;
  createdAt: string;
  updatedAt: string;
  /** The viewer wrote it. */
  mine: boolean;
}

export interface ReviewPage {
  items: Review[];
  page: number;
  hasMore: boolean;
  /** The viewer's own review of this station, if they wrote one. */
  mine: Review | null;
}

export interface Booking {
  id: string;
  stationId: string;
  stationName: string;
  stationSlug: string;
  customerName: string;
  customerPhone: string;
  customerEmail: string | null;
  serviceName: string | null;
  startsAt: string;
  note: string | null;
  status: BookingStatus;
  ownerMessage: string | null;
  createdAt: string;
}

/** A time customers can ask for; not available when accepted bookings fill every bay. */
export interface Slot {
  startsAt: string;
  available: boolean;
}

/** A station waiting for an admin. */
export interface PendingStation {
  id: string;
  slug: string;
  name: string;
  city: string;
  address: string;
  types: StationType[];
  phone: string;
  description: string | null;
  coverUrl: string | null;
  latitude: number;
  longitude: number;
  ownerId: string;
  submittedAt: string | null;
}

export interface ReviewReport {
  id: string;
  reviewId: string;
  stationName: string;
  stationSlug: string;
  authorName: string;
  rating: number;
  comment: string | null;
  reason: ReportReason;
  note: string | null;
  createdAt: string;
}

export interface UploadTicket {
  uploadUrl: string;
  headers: Record<string, string>;
  publicUrl: string;
  expiresAt: string;
}

/** The finder's filters, as in the URL. */
export interface StationQuery {
  lat?: number;
  lng?: number;
  radiusKm?: number;
  /** Stations of any of these types; none: every type. */
  types?: StationType[];
  connector?: Connector;
  openNow?: boolean;
  offers?: boolean;
  q?: string;
  sort?: "distance" | "rating";
  page?: number;
  size?: number;
}

/** Approved stations in numbers (GET /api/v1/stations/stats). */
export interface StationStats {
  charging: {
    stations: number;
    /** Plugs, across every station. */
    chargers: number;
    maxPowerKw: number | null;
    towns: number;
    /** Only connectors some station has, in the usual order. */
    connectors: { connector: Connector; stations: number; chargers: number; maxPowerKw: number }[];
  };
  /** Service and wash stations: `stations` counts each once. */
  service: { stations: number; service: number; wash: number; bookable: number; withOffers: number; towns: number };
}
