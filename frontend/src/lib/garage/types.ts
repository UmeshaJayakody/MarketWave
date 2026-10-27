import type { Condition, FuelType, Transmission } from "@/lib/listings/types";

/** Mirrors listing-service's GarageService views. */
export interface PriceEstimate {
  value: number;
  low: number;
  high: number;
  currency: string;
  comparables: number;
  /** e.g. "10 Toyota Aqua ads from 2016 to 2018" */
  basis: string;
  confidence: "HIGH" | "MEDIUM" | "LOW";
}

export type EstimateStatus = "AVAILABLE" | "NOT_ENOUGH_DATA" | "UNAVAILABLE";

export interface GarageVehicle {
  id: string;
  nickname: string | null;
  brandId: number;
  brand: string;
  modelId: number;
  model: string;
  year: number;
  mileageKm: number | null;
  fuelType: FuelType | null;
  transmission: Transmission | null;
  condition: Condition | null;
  country: string;
  estimateStatus: EstimateStatus;
  estimate: PriceEstimate | null;
  createdAt: string;
}

export interface GarageVehicleRequest {
  brandId: number;
  modelId: number;
  year: number;
  mileageKm?: number;
  fuelType?: FuelType;
  transmission?: Transmission;
  condition?: Condition;
  nickname?: string;
}
