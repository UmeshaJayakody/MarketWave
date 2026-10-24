import { formatPrice } from "@/lib/listings/format";
import type { BookingStatus, DriverOption, Fuel, HostKind, Transmission, VehicleCategory, VehicleStatus } from "./types";

export const CATEGORIES: VehicleCategory[] = ["CAR", "SUV", "VAN", "PICKUP", "MOTORCYCLE", "THREE_WHEELER", "BUS", "LORRY"];
export const CATEGORY_LABELS: Record<VehicleCategory, string> = {
  CAR: "Car", SUV: "SUV", VAN: "Van", PICKUP: "Pickup", MOTORCYCLE: "Motorcycle", THREE_WHEELER: "Three-wheeler",
  BUS: "Bus", LORRY: "Lorry",
};
/** For headings: "Vans for rent". */
export const CATEGORY_PLURALS: Record<VehicleCategory, string> = {
  CAR: "Cars", SUV: "SUVs", VAN: "Vans", PICKUP: "Pickups", MOTORCYCLE: "Motorcycles", THREE_WHEELER: "Three-wheelers",
  BUS: "Buses", LORRY: "Lorries",
};

export const TRANSMISSION_LABELS: Record<Transmission, string> = { AUTOMATIC: "Automatic", MANUAL: "Manual" };
export const FUEL_LABELS: Record<Fuel, string> = { PETROL: "Petrol", DIESEL: "Diesel", HYBRID: "Hybrid", ELECTRIC: "Electric" };
export const HOST_KIND_LABELS: Record<HostKind, string> = { BUSINESS: "Rental business", INDIVIDUAL: "Private owner" };

export const DRIVER_LABELS: Record<DriverOption, string> = {
  SELF_DRIVE: "Self-drive only", WITH_DRIVER: "Comes with a driver", EITHER: "With or without a driver",
};

export const STATUS_LABELS: Record<VehicleStatus, string> = {
  PENDING: "Waiting for approval", APPROVED: "Live", REJECTED: "Needs changes", SUSPENDED: "Taken down", PAUSED: "Paused",
};

export const BOOKING_LABELS: Record<BookingStatus, string> = {
  REQUESTED: "Waiting for the owner", ACCEPTED: "Confirmed", DECLINED: "Declined", CANCELLED: "Cancelled", COMPLETED: "Completed",
};

export const lkr = (amount: number) => formatPrice(amount, "LKR");

/** "4.5" for a rating. */
export const formatRatingOf = (average: number | null) => (average == null ? "" : average.toFixed(1));

/** "Rs 8,000 a day". */
export function perDay(amount: number): string {
  return `${lkr(amount)} a day`;
}

const DAY = new Intl.DateTimeFormat("en-GB", { timeZone: "UTC", weekday: "short", day: "numeric", month: "short" });
const DAY_YEAR = new Intl.DateTimeFormat("en-GB", { timeZone: "UTC", day: "numeric", month: "short", year: "numeric" });
const MONTH = new Intl.DateTimeFormat("en-GB", { timeZone: "UTC", month: "long", year: "numeric" });
const TODAY = new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Colombo", year: "numeric", month: "2-digit", day: "2-digit" });

const utc = (date: string) => new Date(`${date}T00:00:00Z`);

/** "2026-11-07" as "Sat 7 Nov". */
export function formatDay(date: string): string {
  return DAY.format(utc(date));
}

/** "Sat 7 Nov to Mon 9 Nov", or one day when both are the same. */
export function formatDays(from: string, to: string): string {
  return from === to ? formatDay(from) : `${formatDay(from)} to ${formatDay(to)}`;
}

/** "7 Nov 2026". */
export function formatDate(date: string): string {
  return DAY_YEAR.format(utc(date));
}

/** "November 2026" for the first of a month. */
export function formatMonth(date: string): string {
  return MONTH.format(utc(date));
}

/** Today in Sri Lanka, as "2026-10-27". */
export function colomboToday(at: Date): string {
  return TODAY.format(at);
}

/** A day some days after another, as "2026-10-30". */
export function addDays(date: string, days: number): string {
  const next = utc(date);
  next.setUTCDate(next.getUTCDate() + days);
  return next.toISOString().slice(0, 10);
}

/** The coming weekend from a day: Saturday (today, if it is one) and Sunday. */
export function weekendFrom(today: string): { from: string; to: string } {
  const weekday = utc(today).getUTCDay();
  const saturday = addDays(today, weekday === 0 ? 6 : 6 - weekday);
  return { from: saturday, to: addDays(saturday, 1) };
}

/** Rental days, as rental-service counts them: return day minus pickup day, and a same-day rental is one day. */
export function rentalDays(from: string, to: string): number {
  return Math.max(1, Math.round((utc(to).getTime() - utc(from).getTime()) / 86_400_000));
}

/** Pickup and return times on offer, every half hour from 6 AM to 10 PM: [minutes after midnight, "9:30 AM"]. */
export const TIMES: [number, string][] = Array.from({ length: 33 }, (_, i) => {
  const minutes = 6 * 60 + i * 30;
  const hours = Math.floor(minutes / 60);
  return [minutes, `${hours % 12 === 0 ? 12 : hours % 12}:${String(minutes % 60).padStart(2, "0")} ${hours < 12 ? "AM" : "PM"}`];
});

/** "09:30" as "9:30 AM". */
export function formatTime(time: string): string {
  const [h, m] = time.split(":").map(Number);
  return `${h % 12 === 0 ? 12 : h % 12}:${String(m).padStart(2, "0")} ${h < 12 ? "AM" : "PM"}`;
}

/** Whether a day falls inside any of the ranges (both ends included). */
export function isTaken(date: string, ranges: { from: string; to: string }[]): boolean {
  return ranges.some((range) => range.from <= date && date <= range.to);
}
