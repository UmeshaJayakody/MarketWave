/** The trip planner (rental-service): buses that come with their driver and conductor, and travellers' private trips. */

import type { Host, ReportReason, VehicleStatus } from "@/lib/rentals/types";

export type Amenity =
  | "AIR_CONDITIONING" | "RECLINING_SEATS" | "LUGGAGE_HOLD" | "TV" | "SOUND_SYSTEM" | "WIFI" | "USB_CHARGING" | "CURTAINS"
  | "MICROPHONE" | "FIRST_AID" | "FIRE_EXTINGUISHER" | "CCTV" | "GPS_TRACKING";
export type CrewRole = "DRIVER" | "CONDUCTOR";
export type TripPurpose = "TOUR" | "PILGRIMAGE" | "SCHOOL" | "WEDDING" | "STAFF" | "OTHER";
export type SeatLayout = "2x1" | "2x2" | "2x3";
export type RequestStatus = "REQUESTED" | "QUOTED" | "CONFIRMED" | "DECLINED" | "WITHDRAWN" | "COMPLETED";
/** Where a trip's bus stands: none asked, waiting for prices, a price to look at, booked, done. */
export type TripBusStatus = "NONE" | "ASKED" | "QUOTED" | "CONFIRMED" | "COMPLETED";
export type { ReportReason };

/** A driver or conductor, as travellers see them on the bus's page. */
export interface Crew {
  id: string;
  role: CrewRole;
  name: string;
  photoUrl: string | null;
  yearsExperience: number;
  /** Drivers: how many of those years were on buses. */
  busYears: number | null;
  licenceClass: string | null;
  accidentFreeYears: number | null;
  firstAidTrained: boolean;
  languages: string;
  regions: string | null;
  about: string | null;
}

export interface CrewInput {
  role: CrewRole;
  name: string;
  photoUrl?: string | null;
  yearsExperience: number;
  busYears?: number | null;
  licenceClass?: string | null;
  accidentFreeYears?: number | null;
  firstAidTrained: boolean;
  languages: string;
  regions?: string;
  about?: string;
}

/** A bus in the search and on its operator's page. */
export interface BusCard {
  id: string;
  slug: string;
  name: string;
  make: string;
  model: string;
  year: number;
  seats: number;
  layout: SeatLayout;
  amenities: Amenity[];
  imageUrl: string | null;
  city: string;
  latitude: number;
  longitude: number;
  distanceKm: number | null;
  perKmRate: number;
  ratingAverage: number | null;
  ratingCount: number;
  operatorName: string;
  operatorSlug: string;
  driverName: string;
  driverYears: number;
}

export interface BusSearchResult {
  items: BusCard[];
  page: number;
  hasMore: boolean;
}

interface BusFields {
  id: string;
  slug: string;
  name: string;
  make: string;
  model: string;
  year: number;
  seats: number;
  layout: SeatLayout;
  amenities: Amenity[];
  photos: string[];
  description: string | null;
  insurance: string | null;
  routePermit: string | null;
  lastServiceOn: string | null;
  city: string;
  latitude: number;
  longitude: number;
  perKmRate: number;
  minKmPerDay: number;
  /** The driver's and conductor's allowance ("bata") for each day. */
  crewAllowance: number;
  overnightNote: string | null;
  status: VehicleStatus;
  ratingAverage: number | null;
  ratingCount: number;
}

/** A bus's public page: everything about it and its crew. */
export interface BusDetail extends BusFields {
  driver: Crew;
  conductor: Crew;
  operator: Host;
  ownerId: string;
}

/** The operator's view of a bus, to edit. */
export interface OwnedBus extends BusFields {
  driverId: string;
  conductorId: string;
  statusReason: string | null;
  version: number;
}

export interface BusInput {
  name: string;
  make: string;
  model: string;
  year: number;
  seats: number;
  layout: SeatLayout;
  amenities: Amenity[];
  photos: string[];
  description?: string;
  insurance?: string;
  routePermit?: string;
  lastServiceOn?: string | null;
  city: string;
  latitude: number;
  longitude: number;
  perKmRate: number;
  minKmPerDay: number;
  crewAllowance: number;
  overnightNote?: string;
  driverId: string;
  conductorId: string;
  version?: number;
}

/** One of the operator's buses in their list. */
export interface BusSummary {
  id: string;
  slug: string;
  name: string;
  seats: number;
  imageUrl: string | null;
  status: VehicleStatus;
  statusReason: string | null;
  waitingRequests: number;
}

/** A bus waiting for an admin. */
export interface PendingBus {
  id: string;
  slug: string;
  name: string;
  make: string;
  model: string;
  year: number;
  seats: number;
  city: string;
  imageUrl: string | null;
  operatorName: string;
  operatorPhone: string;
  driverName: string | null;
  conductorName: string | null;
  submittedAt: string | null;
}

/** A stop on a trip's schedule. */
export interface Stop {
  day: string;
  /** Minutes after midnight, Sri Lanka time; null for "some time that day". */
  minute: number | null;
  /** "08:30", or null. */
  time: string | null;
  place: string;
  latitude: number | null;
  longitude: number | null;
  note: string | null;
  overnight: boolean;
}

export interface StopInput {
  day: string;
  minute?: number | null;
  place: string;
  latitude?: number | null;
  longitude?: number | null;
  note?: string;
  overnight: boolean;
}

/** A trip: the traveller's own, or an operator's view of one they were asked about. */
export interface Trip {
  id: string;
  title: string;
  purpose: TripPurpose;
  groupSize: number;
  startsOn: string;
  endsOn: string;
  days: number;
  pickupPlace: string;
  pickupLatitude: number;
  pickupLongitude: number;
  notes: string | null;
  /** About how far the bus drives, worked out from the stops. */
  distanceKm: number;
  stops: Stop[];
  cancelled: boolean;
  travellerName: string;
  version: number;
}

export interface TripInput {
  title: string;
  purpose: TripPurpose;
  groupSize: number;
  startsOn: string;
  endsOn: string;
  pickupPlace: string;
  pickupLatitude: number;
  pickupLongitude: number;
  notes?: string;
  stops: StopInput[];
  version?: number;
}

/** One of the traveller's trips in their list, with where its bus stands. */
export interface TripSummary {
  id: string;
  title: string;
  purpose: TripPurpose;
  groupSize: number;
  startsOn: string;
  endsOn: string;
  distanceKm: number;
  cancelled: boolean;
  busStatus: TripBusStatus;
  confirmedBus: string | null;
  quotes: number;
}

/** A request for a bus, for the traveller or the operator. */
export interface TripRequest {
  id: string;
  tripId: string;
  tripTitle: string;
  busId: string;
  busName: string;
  busSlug: string;
  busImageUrl: string | null;
  operatorName: string;
  operatorPhone: string;
  travellerName: string;
  travellerPhone: string;
  startsOn: string;
  endsOn: string;
  groupSize: number;
  distanceKm: number;
  message: string | null;
  status: RequestStatus;
  quoteAmount: number | null;
  /** What the price includes (fuel, tolls, the crew's rooms). */
  quoteNote: string | null;
  ownerMessage: string | null;
  /** What the bus's rates come to for these days and kilometres: a starting point for the operator. */
  suggestedPrice: number;
  reviewable: boolean;
  reviewId: string | null;
  createdAt: string;
}

/** A request with its trip's whole schedule: what the operator quotes on. */
export interface RequestDetail {
  request: TripRequest;
  trip: Trip;
}

/** The traveller's trip with every bus they asked, oldest request first. */
export interface TripDetail {
  trip: Trip;
  requests: TripRequest[];
}

/** The trip planner in numbers: buses taking trips, their operators, seats and home towns. */
export interface TripStats {
  buses: number;
  operators: number;
  seats: number;
  towns: number;
}

/** What rental-service's bus search is asked. */
export interface BusQuery {
  lat?: number;
  lng?: number;
  radiusKm?: number;
  from?: string;
  to?: string;
  seats?: number;
  amenities?: Amenity[];
  maxPerKm?: number;
  q?: string;
  sort?: "distance" | "price" | "rating" | "seats";
  page?: number;
  size?: number;
}
