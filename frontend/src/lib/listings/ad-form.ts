import { z } from "zod";
import type { Condition, FuelType, OwnerAd, PhotoViewName, SaveAdInput, Transmission } from "./types";

/**
 * The sell form keeps every input as the string the browser gives it (selects and number
 * fields alike), validates those strings, and converts to the API shape only on save.
 * That keeps empty optional numbers as "" instead of NaN and the schema easy to read.
 */
const optionalInt = (min: number, max: number, message: string) =>
  z
    .string()
    .trim()
    .refine((value) => value === "" || (/^\d+$/.test(value) && Number(value) >= min && Number(value) <= max), message);

const year = (message: string) => optionalInt(1950, 2100, message);

export const CURRENCY_BY_COUNTRY: Record<string, string> = { LK: "LKR", IN: "INR", AE: "AED", AU: "AUD", GB: "GBP", US: "USD" };

export const adSchema = z
  .object({
    categoryId: z.string().min(1, "Choose a category"),
    brandId: z.string().min(1, "Choose a make"),
    modelId: z.string().min(1, "Choose a model"),
    bodyTypeId: z.string(),
    manufactureYear: year("Enter a year between 1950 and next year").refine((value) => value !== "", "Enter the year of manufacture"),
    registrationYear: year("Enter a year between 1950 and next year"),
    condition: z.enum(["BRAND_NEW", "RECONDITIONED", "USED"], { error: "Choose the condition" }),
    mileageKm: optionalInt(0, 2_000_000, "Enter the mileage in km (up to 2,000,000)"),
    fuelType: z.string(),
    transmission: z.string(),
    engineCc: optionalInt(50, 20_000, "Engine capacity is between 50 and 20,000 cc"),
    color: z.string().trim().max(40, "Keep the colour under 40 characters"),
    title: z.string().trim().min(8, "Use at least 8 characters").max(120, "Keep the title under 120 characters"),
    description: z.string().trim().max(5000, "Keep the description under 5,000 characters"),
    features: z.array(z.string()).max(30),
    price: z
      .string()
      .trim()
      .refine((value) => /^\d{1,13}$/.test(value) && Number(value) > 0, "Enter the price as a whole number"),
    currency: z.string().length(3),
    negotiable: z.boolean(),
    country: z.string().length(2, "Choose a country"),
    city: z.string().trim().min(1, "Enter the city").max(100),
    contactPhone: z.string().trim().max(30).regex(/^[+0-9 ()-]*$/, "Use digits, spaces and + ( ) - only"),
    showPhone: z.boolean(),
    availability: z.enum(["IN_STOCK", "PRE_ORDER"]),
    expectedArrival: z.string().trim(),
    originCountry: z.string(),
  })
  .superRefine((values, context) => {
    const maxYear = new Date().getFullYear() + 1;
    if (Number(values.manufactureYear) > maxYear) {
      context.addIssue({ code: "custom", path: ["manufactureYear"], message: `The year can't be later than ${maxYear}` });
    }
    if (values.registrationYear && Number(values.registrationYear) < Number(values.manufactureYear)) {
      context.addIssue({ code: "custom", path: ["registrationYear"], message: "Registered before it was made? Check the years" });
    }
    if (values.showPhone && !values.contactPhone) {
      context.addIssue({ code: "custom", path: ["contactPhone"], message: "Add a phone number to show it on the ad" });
    }
    if (values.availability === "PRE_ORDER") {
      if (!/^\d{4}-(0[1-9]|1[0-2])$/.test(values.expectedArrival)) {
        context.addIssue({ code: "custom", path: ["expectedArrival"], message: "Choose the month it should arrive" });
      }
      if (!values.originCountry) {
        context.addIssue({ code: "custom", path: ["originCountry"], message: "Choose where it comes from" });
      }
    }
    if (values.condition !== "BRAND_NEW" && values.mileageKm === "") {
      context.addIssue({ code: "custom", path: ["mileageKm"], message: "Buyers expect the mileage of a used vehicle" });
    }
  });

export type AdFormValues = z.infer<typeof adSchema>;

/** Fields on each wizard step, validated before moving on. */
export const STEP_FIELDS = {
  vehicle: ["availability", "expectedArrival", "originCountry", "categoryId", "brandId", "modelId", "bodyTypeId", "manufactureYear", "registrationYear", "condition", "mileageKm", "fuelType", "transmission", "engineCc", "color"],
  details: ["title", "description", "features", "price", "currency", "negotiable", "country", "city", "contactPhone", "showPhone"],
} as const satisfies Record<string, readonly (keyof AdFormValues)[]>;

export const AD_FIELDS = [...STEP_FIELDS.vehicle, ...STEP_FIELDS.details] as const;

export function emptyAdValues(defaults: { country?: string; city?: string | null; phone?: string | null } = {}): AdFormValues {
  const country = defaults.country ?? "LK";
  return {
    categoryId: "", brandId: "", modelId: "", bodyTypeId: "", manufactureYear: "", registrationYear: "",
    condition: "USED", mileageKm: "", fuelType: "", transmission: "", engineCc: "", color: "",
    title: "", description: "", features: [], price: "", currency: CURRENCY_BY_COUNTRY[country] ?? "USD", negotiable: true,
    country, city: defaults.city ?? "", contactPhone: defaults.phone ?? "", showPhone: Boolean(defaults.phone),
    availability: "IN_STOCK", expectedArrival: "", originCountry: "",
  };
}

const text = (value: number | string | null | undefined) => (value == null ? "" : String(value));

export function adToValues(ad: OwnerAd): AdFormValues {
  const { vehicle } = ad;
  return {
    categoryId: text(vehicle.categoryId), brandId: text(vehicle.brandId), modelId: text(vehicle.modelId),
    bodyTypeId: text(vehicle.bodyTypeId), manufactureYear: text(vehicle.manufactureYear),
    registrationYear: text(vehicle.registrationYear), condition: vehicle.condition, mileageKm: text(vehicle.mileageKm),
    fuelType: vehicle.fuelType ?? "", transmission: vehicle.transmission ?? "", engineCc: text(vehicle.engineCc),
    color: vehicle.color ?? "", title: ad.title, description: ad.description ?? "",
    features: vehicle.features.map((feature) => feature.value), price: text(Math.round(ad.price)), currency: ad.currency,
    negotiable: ad.negotiable, country: ad.country, city: ad.city, contactPhone: ad.contactPhone ?? "", showPhone: ad.showPhone,
    availability: ad.availability?.type ?? "IN_STOCK", expectedArrival: ad.availability?.expectedArrival ?? "",
    originCountry: ad.availability?.originCountry ?? "",
  };
}

const int = (value: string) => (value.trim() === "" ? undefined : Number(value));
const optional = (value: string) => value.trim() || undefined;

export function valuesToInput(values: AdFormValues): SaveAdInput {
  return {
    title: values.title.trim(),
    description: optional(values.description),
    categoryId: Number(values.categoryId),
    brandId: Number(values.brandId),
    modelId: Number(values.modelId),
    bodyTypeId: int(values.bodyTypeId),
    manufactureYear: Number(values.manufactureYear),
    registrationYear: int(values.registrationYear),
    mileageKm: int(values.mileageKm),
    fuelType: (optional(values.fuelType) as FuelType | undefined),
    transmission: (optional(values.transmission) as Transmission | undefined),
    condition: values.condition as Condition,
    engineCc: int(values.engineCc),
    color: optional(values.color),
    features: values.features,
    price: Number(values.price),
    currency: values.currency,
    negotiable: values.negotiable,
    country: values.country,
    city: values.city.trim(),
    contactPhone: optional(values.contactPhone),
    showPhone: values.showPhone,
    availability: values.availability,
    ...(values.availability === "PRE_ORDER"
      ? { expectedArrival: values.expectedArrival, originCountry: values.originCountry }
      : {}),
  };
}

/** "2017 Toyota Aqua G" style title from what the seller picked. */
export function suggestTitle(year: string, brand?: string, model?: string): string {
  return [year, brand, model].filter(Boolean).join(" ");
}

/** Shots buyers look for, in the order new uploads are labelled. */
const VIEW_ORDER: PhotoViewName[] = [
  "FRONT_ANGLE", "REAR_ANGLE", "FRONT", "BACK", "LEFT", "RIGHT", "INTERIOR_FRONT", "DASHBOARD", "INTERIOR_BACK", "ENGINE", "TRUNK", "WHEELS",
];

export function nextView(taken: PhotoViewName[]): PhotoViewName {
  return VIEW_ORDER.find((view) => !taken.includes(view)) ?? "OTHER";
}

export const ACCEPTED_TYPES = ["image/jpeg", "image/png", "image/webp"];
export const MAX_PHOTO_BYTES = 10 * 1024 * 1024;
export const MAX_PHOTOS = 20;

/** Why a file can't be uploaded, or null when it can. */
export function rejectFile(file: { type: string; size: number }): string | null {
  if (!ACCEPTED_TYPES.includes(file.type)) return "Use JPEG, PNG or WebP photos";
  if (file.size > MAX_PHOTO_BYTES) return "Photos must be 10 MB or smaller";
  return null;
}
