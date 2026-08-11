import { api } from "@/lib/api/client";
import type { GarageVehicle, GarageVehicleRequest } from "./types";

export const garageApi = {
  list: () => api<GarageVehicle[]>("/api/v1/garage"),
  add: (vehicle: GarageVehicleRequest) => api<GarageVehicle>("/api/v1/garage", { method: "POST", body: vehicle }),
  remove: (id: string) => api<void>(`/api/v1/garage/${id}`, { method: "DELETE" }),
};

export const garageKeys = { all: ["garage"] as const };
