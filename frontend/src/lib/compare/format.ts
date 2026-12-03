import { formatPrice } from "@/lib/listings/format";
import type { CompareFacts, Difference } from "./types";

/** What a comparison calls a vehicle: "2017 Toyota Aqua". */
export function shortName(facts: Pick<CompareFacts, "year" | "brand" | "model">): string {
  return `${facts.year} ${facts.brand} ${facts.model}`;
}

/** listing-service's feature catalog (VehicleFeature), as the read model keeps it: lower-case codes. */
const FEATURES: Record<string, string> = {
  air_conditioning: "Air conditioning", power_steering: "Power steering", power_windows: "Power windows",
  abs: "ABS brakes", airbags: "Airbags", reverse_camera: "Reverse camera", parking_sensors: "Parking sensors",
  cruise_control: "Cruise control", keyless_entry: "Keyless entry", push_start: "Push start", navigation: "Navigation",
  bluetooth: "Bluetooth audio", sunroof: "Sunroof", leather_seats: "Leather seats", alloy_wheels: "Alloy wheels",
  four_wheel_drive: "4WD / AWD", turbo: "Turbo", lane_assist: "Lane assist",
  adaptive_headlights: "LED / adaptive headlights", one_owner: "Single owner", service_history: "Full service history",
};

/** A feature code as people read it: "reverse_camera" is "Reverse camera"; one not in the catalog is spelled out. */
export function featureName(code: string): string {
  const known = FEATURES[code.toLowerCase()];
  if (known) return known;
  const words = code.toLowerCase().replaceAll("_", " ");
  return words.charAt(0).toUpperCase() + words.slice(1);
}

const plural = (count: number, one: string, many: string) => `${count.toLocaleString("en")} ${count === 1 ? one : many}`;

/** A difference as the side that wins it reads: "Rs 450,000 cheaper", "2 years newer". */
export function differencePhrase(difference: Difference): string {
  const by = difference.by ?? 0;
  switch (difference.fact) {
    case "price":
      return `${formatPrice(by, difference.unit ?? "LKR")} cheaper`;
    case "year":
      return `${plural(by, "year", "years")} newer`;
    case "mileage":
      return `${by.toLocaleString("en")} km fewer on the clock`;
    case "condition":
      return "Better condition";
    case "features":
      return `${plural(by, "more feature", "more features")}`;
    case "engine":
      return `Engines differ by ${by.toLocaleString("en")} cc`;
  }
}
