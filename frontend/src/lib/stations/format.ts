import { formatPrice } from "@/lib/listings/format";
import type { BookingStatus, Connector, Day, Hours, StationStatus, StationType } from "./types";

/** Stations keep Sri Lanka time: opening hours, open now and booking times. */
export const STATION_ZONE = "Asia/Colombo";

export const TYPES: StationType[] = ["SERVICE", "WASH", "CHARGING"];
export const TYPE_LABELS: Record<StationType, string> = { SERVICE: "Service", WASH: "Wash", CHARGING: "EV charging" };
/** Plural, for headings and filters: "Service stations". */
export const TYPE_PLURALS: Record<StationType, string> = {
  SERVICE: "Service stations", WASH: "Wash stations", CHARGING: "EV charging stations",
};

export const CONNECTORS: Connector[] = ["CCS2", "TYPE2", "CHADEMO", "GBT", "TYPE1"];
export const CONNECTOR_LABELS: Record<Connector, string> = {
  CCS2: "CCS2", TYPE2: "Type 2", CHADEMO: "CHAdeMO", GBT: "GB/T", TYPE1: "Type 1",
};
/** What each connector is, for drivers choosing one: the current it carries and which vehicles use it. */
export const CONNECTOR_GUIDE: Record<Connector, { current: string; body: string }> = {
  CCS2: { current: "DC fast", body: "Fast charging for most new EVs sold today, from BYD, Hyundai, Kia, MG and others." },
  TYPE2: { current: "AC", body: "Everyday charging at homes, hotels and offices. Most EVs outside Japan and America have it." },
  CHADEMO: { current: "DC fast", body: "Fast charging for Japanese EVs such as the Nissan Leaf." },
  GBT: { current: "AC and DC", body: "China's standard, on some vehicles imported from China." },
  TYPE1: { current: "AC", body: "Slower charging for older Japanese and American EVs and plug-in hybrids." },
};

export const DAYS: Day[] = ["MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"];
export const DAY_LABELS: Record<Day, string> = {
  MON: "Monday", TUE: "Tuesday", WED: "Wednesday", THU: "Thursday", FRI: "Friday", SAT: "Saturday", SUN: "Sunday",
};

export const STATUS_LABELS: Record<StationStatus, string> = {
  PENDING: "Waiting for approval", APPROVED: "Live", REJECTED: "Needs changes", SUSPENDED: "Taken down",
};

export const BOOKING_LABELS: Record<BookingStatus, string> = {
  REQUESTED: "Waiting for the station", ACCEPTED: "Confirmed", DECLINED: "Declined", CANCELLED: "Cancelled",
};

/** "60 kW", "7.4 kW". */
export function formatKw(kw: number): string {
  return `${Number.isInteger(kw) ? kw : kw.toFixed(1)} kW`;
}

/** "650 m", "4.2 km", "35 km". */
export function formatDistance(km: number): string {
  if (km < 1) return `${Math.max(10, Math.round((km * 1000) / 10) * 10)} m`;
  return km < 10 ? `${km.toFixed(1)} km` : `${Math.round(km)} km`;
}

/** A service's price, or "Ask" when it depends on the vehicle. */
export function formatServicePrice(price: number | null): string {
  return price == null ? "Ask" : formatPrice(price, "LKR");
}

/** "45 min", "1 h 30 min". */
export function formatMinutes(minutes: number | null): string | null {
  if (!minutes) return null;
  const hours = Math.floor(minutes / 60);
  const rest = minutes % 60;
  return hours === 0 ? `${rest} min` : rest === 0 ? `${hours} h` : `${hours} h ${rest} min`;
}

/** "08:00" as "8:00 AM". */
export function formatClock(time: string): string {
  const [h, m] = time.split(":").map(Number);
  return `${h % 12 === 0 ? 12 : h % 12}:${String(m).padStart(2, "0")} ${h < 12 ? "AM" : "PM"}`;
}

const PARTS = new Intl.DateTimeFormat("en-GB", {
  timeZone: STATION_ZONE, weekday: "short", hour: "2-digit", minute: "2-digit", hourCycle: "h23",
});
const WEEKDAYS: Record<string, Day> = { Mon: "MON", Tue: "TUE", Wed: "WED", Thu: "THU", Fri: "FRI", Sat: "SAT", Sun: "SUN" };

/** The day and "HH:mm" in Sri Lanka at a moment. */
export function colomboClock(at: Date): { day: Day; time: string } {
  const parts = Object.fromEntries(PARTS.formatToParts(at).map((part) => [part.type, part.value]));
  return { day: WEEKDAYS[parts.weekday], time: `${parts.hour}:${parts.minute}` };
}

/**
 * Whether the station is open at a moment, and the next change: "Open · closes 5:00 PM",
 * "Closed · opens Tuesday 8:00 AM". Null when it lists no hours at all.
 */
export function openingStatus(hours: Hours[], at: Date): { open: boolean; text: string } | null {
  if (hours.length === 0) return null;
  const { day, time } = colomboClock(at);
  const byDay = new Map(hours.map((entry) => [entry.day, entry]));
  const today = byDay.get(day);
  if (today && today.opens <= time && time < today.closes) {
    return { open: true, text: `Open · closes ${formatClock(today.closes)}` };
  }
  if (today && time < today.opens) {
    return { open: false, text: `Closed · opens ${formatClock(today.opens)}` };
  }
  const start = DAYS.indexOf(day);
  for (let ahead = 1; ahead <= 7; ahead++) {
    const next = byDay.get(DAYS[(start + ahead) % 7]);
    if (next) {
      const when = ahead === 1 ? "tomorrow" : DAY_LABELS[next.day];
      return { open: false, text: `Closed · opens ${when} ${formatClock(next.opens)}` };
    }
  }
  return null;
}

const SLOT_TIME = new Intl.DateTimeFormat("en-GB", { timeZone: STATION_ZONE, hour: "numeric", minute: "2-digit", hour12: true });
const BOOKING_TIME = new Intl.DateTimeFormat("en-GB", {
  timeZone: STATION_ZONE, weekday: "short", day: "numeric", month: "short", hour: "numeric", minute: "2-digit", hour12: true,
});
const DATE_ONLY = new Intl.DateTimeFormat("en-CA", { timeZone: STATION_ZONE, year: "numeric", month: "2-digit", day: "2-digit" });
const DATE_LABEL = new Intl.DateTimeFormat("en-GB", { timeZone: "UTC", weekday: "short", day: "numeric", month: "short" });

const upper = (text: string) => text.replace(/\b(am|pm)\b/g, (match) => match.toUpperCase());

/** A booking time as "10:00 AM". */
export function formatSlot(iso: string): string {
  return upper(SLOT_TIME.format(new Date(iso)));
}

/** A booking as "Wed 28 Oct, 10:00 AM", in Sri Lanka time. */
export function formatBookingTime(iso: string): string {
  return upper(BOOKING_TIME.format(new Date(iso)));
}

/** The date in Sri Lanka, as "2026-10-28", some days from a moment. */
export function colomboDate(at: Date, plusDays = 0): string {
  return DATE_ONLY.format(new Date(at.getTime() + plusDays * 86_400_000));
}

/** "2026-10-28" as "Wed 28 Oct". */
export function formatDay(date: string): string {
  return DATE_LABEL.format(new Date(`${date}T00:00:00Z`));
}

/** Directions to the pin in Google Maps (the app on phones), from wherever the person is. */
export function directionsUrl(latitude: number, longitude: number): string {
  return `https://www.google.com/maps/dir/?api=1&destination=${latitude},${longitude}`;
}

/** The same place on OpenStreetMap. */
export function osmUrl(latitude: number, longitude: number): string {
  return `https://www.openstreetmap.org/?mlat=${latitude}&mlon=${longitude}#map=17/${latitude}/${longitude}`;
}

/** "4.5" for a rating, or null when there are no reviews yet. */
export function formatRating(average: number | null): string | null {
  return average == null ? null : average.toFixed(1);
}
