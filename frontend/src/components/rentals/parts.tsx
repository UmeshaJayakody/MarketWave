import { BikeIcon, BusIcon, CarFrontIcon, CarIcon, TruckIcon, type LucideIcon } from "lucide-react";
import { StatusBadge, type StatusTone } from "@/components/ui/status-badge";
import { BOOKING_LABELS, STATUS_LABELS } from "@/lib/rentals/format";
import type { BookingStatus, VehicleCategory, VehicleStatus } from "@/lib/rentals/types";

export const CATEGORY_ICONS: Record<VehicleCategory, LucideIcon> = {
  CAR: CarIcon, SUV: CarFrontIcon, VAN: BusIcon, PICKUP: TruckIcon, MOTORCYCLE: BikeIcon, THREE_WHEELER: CarIcon,
  BUS: BusIcon, LORRY: TruckIcon,
};

const VEHICLE_TONES: Record<VehicleStatus, StatusTone> = {
  PENDING: "waiting", APPROVED: "live", REJECTED: "attention", SUSPENDED: "stopped", PAUSED: "draft",
};

export function VehicleStatusBadge({ status }: { status: VehicleStatus }) {
  return <StatusBadge tone={VEHICLE_TONES[status]}>{STATUS_LABELS[status]}</StatusBadge>;
}

const BOOKING_TONES: Record<BookingStatus, StatusTone> = {
  REQUESTED: "waiting", ACCEPTED: "live", DECLINED: "attention", CANCELLED: "stopped", COMPLETED: "sold",
};

export function RentalStatusBadge({ status, owner }: { status: BookingStatus; owner?: boolean }) {
  return <StatusBadge tone={BOOKING_TONES[status]}>{owner && status === "REQUESTED" ? "New request" : BOOKING_LABELS[status]}</StatusBadge>;
}
