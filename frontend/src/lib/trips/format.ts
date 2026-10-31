import { addDays, lkr } from "@/lib/rentals/format";
import type { Amenity, RequestStatus, SeatLayout, Stop, TripBusStatus, TripPurpose } from "./types";

export const AMENITIES: Amenity[] = [
  "AIR_CONDITIONING", "RECLINING_SEATS", "LUGGAGE_HOLD", "TV", "SOUND_SYSTEM", "WIFI", "USB_CHARGING", "CURTAINS", "MICROPHONE",
  "FIRST_AID", "FIRE_EXTINGUISHER", "CCTV", "GPS_TRACKING",
];

export const AMENITY_LABELS: Record<Amenity, string> = {
  AIR_CONDITIONING: "Air conditioning", RECLINING_SEATS: "Reclining seats", LUGGAGE_HOLD: "Luggage hold", TV: "TV",
  SOUND_SYSTEM: "Sound system", WIFI: "Wi-Fi", USB_CHARGING: "USB charging", CURTAINS: "Curtains", MICROPHONE: "Microphone",
  FIRST_AID: "First aid kit", FIRE_EXTINGUISHER: "Fire extinguisher", CCTV: "CCTV", GPS_TRACKING: "GPS tracking",
};

/** The filters people use most, in the search's sidebar. */
export const AMENITY_FILTERS: Amenity[] = ["AIR_CONDITIONING", "RECLINING_SEATS", "LUGGAGE_HOLD", "WIFI", "USB_CHARGING", "SOUND_SYSTEM"];

export const PURPOSES: TripPurpose[] = ["TOUR", "PILGRIMAGE", "SCHOOL", "WEDDING", "STAFF", "OTHER"];
export const PURPOSE_LABELS: Record<TripPurpose, string> = {
  TOUR: "Tour", PILGRIMAGE: "Pilgrimage", SCHOOL: "School trip", WEDDING: "Wedding", STAFF: "Staff outing", OTHER: "Other",
};

export const LAYOUTS: SeatLayout[] = ["2x1", "2x2", "2x3"];
export const LAYOUT_LABELS: Record<SeatLayout, string> = { "2x1": "2 + 1 (wide seats)", "2x2": "2 + 2", "2x3": "2 + 3" };

/** A request as the traveller reads it. */
export const REQUEST_LABELS: Record<RequestStatus, string> = {
  REQUESTED: "Waiting for a price", QUOTED: "Price sent", CONFIRMED: "Booked", DECLINED: "Can't take it", WITHDRAWN: "Withdrawn",
  COMPLETED: "Done",
};

/** A request as the operator reads it. */
export const OPERATOR_REQUEST_LABELS: Record<RequestStatus, string> = {
  REQUESTED: "New request", QUOTED: "Price sent", CONFIRMED: "Confirmed", DECLINED: "Declined", WITHDRAWN: "Withdrawn",
  COMPLETED: "Done",
};

export const BUS_STATUS_LABELS: Record<TripBusStatus, string> = {
  NONE: "No bus asked yet", ASKED: "Waiting for prices", QUOTED: "Prices to look at", CONFIRMED: "Bus booked", COMPLETED: "Done",
};

/** "Rs 180 a km". */
export function perKm(amount: number): string {
  return `${lkr(amount)} a km`;
}

/** "3 days" or "1 day". */
export function dayCount(days: number): string {
  return `${days} ${days === 1 ? "day" : "days"}`;
}

/** Every day of a trip, first to last. */
export function tripDays(from: string, to: string): string[] {
  const days: string[] = [];
  for (let day = from; day <= to && days.length < 60; day = addDays(day, 1)) days.push(day);
  return days;
}

/** The stops of each day of a trip, in order; days without stops are there too. */
export function scheduleByDay(from: string, to: string, stops: Pick<Stop, "day">[]): Map<string, number[]> {
  const days = new Map<string, number[]>(tripDays(from, to).map((day) => [day, []]));
  stops.forEach((stop, index) => days.get(stop.day)?.push(index));
  return days;
}

/** Minutes after midnight as "08:30", for time inputs. */
export function clockOf(minute: number): string {
  return `${String(Math.floor(minute / 60)).padStart(2, "0")}:${String(minute % 60).padStart(2, "0")}`;
}

/** "08:30" from a time input as minutes after midnight; null when empty. */
export function minuteOf(time: string): number | null {
  const match = /^(\d{1,2}):(\d{2})$/.exec(time.trim());
  if (!match) return null;
  const minutes = Number(match[1]) * 60 + Number(match[2]);
  return minutes >= 0 && minutes < 1440 ? minutes : null;
}

/** "Day 2 · Sat 8 Nov" headings use this: which day of the trip a date is (1 for the first). */
export function dayNumber(startsOn: string, day: string): number {
  return Math.round((new Date(`${day}T00:00:00Z`).getTime() - new Date(`${startsOn}T00:00:00Z`).getTime()) / 86_400_000) + 1;
}

/** Roads wind: the straight line between stops times this is about the road distance (as rental-service counts it). */
const ROAD_FACTOR = 1.3;

function haversineKm(lat1: number, lng1: number, lat2: number, lng2: number): number {
  const rad = (degrees: number) => (degrees * Math.PI) / 180;
  const dLat = rad(lat2 - lat1);
  const dLng = rad(lng2 - lng1);
  const a = Math.sin(dLat / 2) ** 2 + Math.cos(rad(lat1)) * Math.cos(rad(lat2)) * Math.sin(dLng / 2) ** 2;
  return 6371 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
}

/**
 * About how far the bus drives: from the pickup through each stop with a point, in order, and
 * back. The planner shows it as you add stops; rental-service works out the same number on save.
 */
export function estimateKm(pickup: { latitude: number; longitude: number } | null,
                           stops: { latitude: number | null; longitude: number | null }[]): number {
  if (!pickup) return 0;
  let km = 0;
  let at = pickup;
  for (const stop of stops) {
    if (stop.latitude == null || stop.longitude == null) continue;
    km += haversineKm(at.latitude, at.longitude, stop.latitude, stop.longitude);
    at = { latitude: stop.latitude, longitude: stop.longitude };
  }
  km += haversineKm(at.latitude, at.longitude, pickup.latitude, pickup.longitude);
  return Math.round(km * ROAD_FACTOR);
}
