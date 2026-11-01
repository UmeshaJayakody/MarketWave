import {
  BanIcon,
  BellIcon,
  CalendarCheckIcon,
  CalendarClockIcon,
  CalendarXIcon,
  CircleCheckIcon,
  ClockIcon,
  CreditCardIcon,
  GavelIcon,
  HandshakeIcon,
  MegaphoneIcon,
  TrophyIcon,
  MessageSquareIcon,
  SearchIcon,
  ShipIcon,
  SparklesIcon,
  StarIcon,
  TriangleAlertIcon,
  type LucideIcon,
} from "lucide-react";
import Image from "next/image";
import { RelativeTime } from "@/components/ui/relative-time";
import type { AppNotification } from "@/lib/notifications/types";
import { cn } from "@/lib/utils";

const ICONS: Record<string, { icon: LucideIcon; tone: string }> = {
  WELCOME: { icon: SparklesIcon, tone: "bg-primary/10 text-primary" },
  AD_LIVE: { icon: CircleCheckIcon, tone: "bg-success/15 text-success" },
  AD_REJECTED: { icon: TriangleAlertIcon, tone: "bg-warning/20 text-foreground" },
  AD_EXPIRED: { icon: ClockIcon, tone: "bg-muted text-muted-foreground" },
  AD_TAKEN_DOWN: { icon: BanIcon, tone: "bg-destructive/15 text-destructive" },
  SAVED_SEARCH_MATCH: { icon: SearchIcon, tone: "bg-primary/10 text-primary" },
  NEW_MESSAGE: { icon: MessageSquareIcon, tone: "bg-primary/10 text-primary" },
  SLOT_NEEDED: { icon: CreditCardIcon, tone: "bg-warning/20 text-foreground" },
  PAYMENT_SUCCEEDED: { icon: CircleCheckIcon, tone: "bg-success/15 text-success" },
  PAYMENT_FAILED: { icon: TriangleAlertIcon, tone: "bg-destructive/15 text-destructive" },
  OUTBID: { icon: GavelIcon, tone: "bg-warning/20 text-foreground" },
  AUCTION_WON: { icon: TrophyIcon, tone: "bg-success/15 text-success" },
  AUCTION_ENDED: { icon: GavelIcon, tone: "bg-primary/10 text-primary" },
  PREORDER_REGISTERED: { icon: CalendarClockIcon, tone: "bg-primary/10 text-primary" },
  PREORDER_STAGE: { icon: ShipIcon, tone: "bg-primary/10 text-primary" },
  PREORDER_DEPOSIT: { icon: CircleCheckIcon, tone: "bg-success/15 text-success" },
  PREORDER_CLOSED: { icon: CalendarClockIcon, tone: "bg-muted text-muted-foreground" },
  PREORDER_NOTE: { icon: MessageSquareIcon, tone: "bg-primary/10 text-primary" },
  WANTED_MATCH: { icon: MegaphoneIcon, tone: "bg-primary/10 text-primary" },
  WANTED_OFFER: { icon: HandshakeIcon, tone: "bg-success/15 text-success" },
  STATION_LIVE: { icon: CircleCheckIcon, tone: "bg-success/15 text-success" },
  STATION_REJECTED: { icon: TriangleAlertIcon, tone: "bg-warning/20 text-foreground" },
  STATION_SUSPENDED: { icon: BanIcon, tone: "bg-destructive/15 text-destructive" },
  BOOKING_REQUESTED: { icon: CalendarClockIcon, tone: "bg-primary/10 text-primary" },
  BOOKING_ANSWERED: { icon: CalendarCheckIcon, tone: "bg-success/15 text-success" },
  BOOKING_CANCELLED: { icon: CalendarXIcon, tone: "bg-muted text-muted-foreground" },
  STATION_REVIEW: { icon: StarIcon, tone: "bg-primary/10 text-primary" },
  RENTAL_LIVE: { icon: CircleCheckIcon, tone: "bg-success/15 text-success" },
  RENTAL_REJECTED: { icon: TriangleAlertIcon, tone: "bg-warning/20 text-foreground" },
  RENTAL_SUSPENDED: { icon: BanIcon, tone: "bg-destructive/15 text-destructive" },
  RENTAL_REQUESTED: { icon: CalendarClockIcon, tone: "bg-primary/10 text-primary" },
  RENTAL_ANSWERED: { icon: CalendarCheckIcon, tone: "bg-success/15 text-success" },
  RENTAL_CANCELLED: { icon: CalendarXIcon, tone: "bg-muted text-muted-foreground" },
  RENTAL_COMPLETED: { icon: StarIcon, tone: "bg-primary/10 text-primary" },
  RENTAL_DEPOSIT: { icon: CircleCheckIcon, tone: "bg-success/15 text-success" },
  RENTAL_REVIEW: { icon: StarIcon, tone: "bg-primary/10 text-primary" },
  TRIP_BUS_LIVE: { icon: CircleCheckIcon, tone: "bg-success/15 text-success" },
  TRIP_BUS_REJECTED: { icon: TriangleAlertIcon, tone: "bg-warning/20 text-foreground" },
  TRIP_BUS_SUSPENDED: { icon: BanIcon, tone: "bg-destructive/15 text-destructive" },
  TRIP_REQUESTED: { icon: CalendarClockIcon, tone: "bg-primary/10 text-primary" },
  TRIP_QUOTED: { icon: CalendarClockIcon, tone: "bg-primary/10 text-primary" },
  TRIP_DECLINED: { icon: CalendarXIcon, tone: "bg-muted text-muted-foreground" },
  TRIP_CONFIRMED: { icon: CalendarCheckIcon, tone: "bg-success/15 text-success" },
  TRIP_WITHDRAWN: { icon: CalendarXIcon, tone: "bg-muted text-muted-foreground" },
  TRIP_COMPLETED: { icon: StarIcon, tone: "bg-primary/10 text-primary" },
  TRIP_REVIEW: { icon: StarIcon, tone: "bg-primary/10 text-primary" },
};

/** One notification: what happened, when, and a dot while unread. Used by the bell and the full list. */
export function NotificationRow({ notification, compact = false }: { notification: AppNotification; compact?: boolean }) {
  const { icon: Icon, tone } = ICONS[notification.type] ?? { icon: BellIcon, tone: "bg-muted text-muted-foreground" };
  return (
    <div className="flex w-full items-start gap-3 text-left">
      {notification.imageUrl ? (
        <Image src={notification.imageUrl} alt="" width={40} height={40} unoptimized
          className="size-10 shrink-0 rounded-md object-cover" />
      ) : (
        <span className={cn("flex size-10 shrink-0 items-center justify-center rounded-pill [&_svg]:size-5", tone)}>
          <Icon />
        </span>
      )}
      <span className="min-w-0 flex-1">
        <span className={cn("block text-sm", notification.read ? "font-medium" : "font-semibold")}>{notification.title}</span>
        {notification.body && (
          <span className={cn("block text-sm text-muted-foreground", compact && "line-clamp-2")}>{notification.body}</span>
        )}
        <span className="block pt-0.5 text-xs text-muted-foreground">
          <RelativeTime iso={notification.createdAt} />
        </span>
      </span>
      {!notification.read && <span className="mt-1.5 size-2 shrink-0 rounded-full bg-primary" aria-label="Unread" />}
    </div>
  );
}
