import {
  ArmchairIcon, BlindsIcon, BriefcaseMedicalIcon, CctvIcon, FireExtinguisherIcon, LuggageIcon, MicIcon, NavigationIcon, SnowflakeIcon,
  SpeakerIcon, TvIcon, UsbIcon, WifiIcon, type LucideIcon,
} from "lucide-react";
import { StatusBadge, type StatusTone } from "@/components/ui/status-badge";
import { AMENITY_LABELS, BUS_STATUS_LABELS, OPERATOR_REQUEST_LABELS, REQUEST_LABELS } from "@/lib/trips/format";
import type { Amenity, RequestStatus, TripBusStatus } from "@/lib/trips/types";
import { cn } from "@/lib/utils";

export const AMENITY_ICONS: Record<Amenity, LucideIcon> = {
  AIR_CONDITIONING: SnowflakeIcon, RECLINING_SEATS: ArmchairIcon, LUGGAGE_HOLD: LuggageIcon, TV: TvIcon, SOUND_SYSTEM: SpeakerIcon,
  WIFI: WifiIcon, USB_CHARGING: UsbIcon, CURTAINS: BlindsIcon, MICROPHONE: MicIcon, FIRST_AID: BriefcaseMedicalIcon,
  FIRE_EXTINGUISHER: FireExtinguisherIcon, CCTV: CctvIcon, GPS_TRACKING: NavigationIcon,
};

/** A bus's amenities as icon-and-word tags, in the catalogue's order. */
export function AmenityList({ amenities, className }: { amenities: Amenity[]; className?: string }) {
  const order = Object.keys(AMENITY_LABELS) as Amenity[];
  return (
    <ul aria-label="On board" className={cn("flex flex-wrap gap-x-4 gap-y-2 text-sm", className)}>
      {order.filter((amenity) => amenities.includes(amenity)).map((amenity) => {
        const Icon = AMENITY_ICONS[amenity];
        return <li key={amenity} className="flex items-center gap-1.5"><Icon aria-hidden className="size-4 text-muted-foreground" /> {AMENITY_LABELS[amenity]}</li>;
      })}
    </ul>
  );
}

const REQUEST_TONES: Record<RequestStatus, StatusTone> = {
  REQUESTED: "waiting", QUOTED: "attention", CONFIRMED: "live", DECLINED: "stopped", WITHDRAWN: "draft", COMPLETED: "sold",
};

/** Where a request stands, worded for the traveller or (with `operator`) the bus's operator. */
export function RequestStatusBadge({ status, operator }: { status: RequestStatus; operator?: boolean }) {
  return <StatusBadge tone={REQUEST_TONES[status]}>{(operator ? OPERATOR_REQUEST_LABELS : REQUEST_LABELS)[status]}</StatusBadge>;
}

const TRIP_TONES: Record<TripBusStatus, StatusTone> = {
  NONE: "draft", ASKED: "waiting", QUOTED: "attention", CONFIRMED: "live", COMPLETED: "sold",
};

export function TripBusBadge({ status, cancelled }: { status: TripBusStatus; cancelled?: boolean }) {
  return cancelled ? <StatusBadge tone="stopped">Cancelled</StatusBadge>
    : <StatusBadge tone={TRIP_TONES[status]}>{BUS_STATUS_LABELS[status]}</StatusBadge>;
}
