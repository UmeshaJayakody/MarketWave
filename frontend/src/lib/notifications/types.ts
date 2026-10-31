export type NotificationCategory =
  | "ACCOUNT"
  | "LISTINGS"
  | "SAVED_SEARCHES"
  | "MESSAGES"
  | "PAYMENTS"
  | "AUCTIONS"
  | "RESERVATIONS"
  | "WANTED"
  | "STATIONS"
  | "RENTALS"
  | "TRIPS";

export interface AppNotification {
  id: string;
  category: NotificationCategory;
  type: string;
  title: string;
  body: string | null;
  /** A path in this app, e.g. /ads/toyota-aqua-2017-3f9c1a */
  link: string | null;
  imageUrl: string | null;
  createdAt: string;
  read: boolean;
}

export interface NotificationPreference {
  category: NotificationCategory;
  inApp: boolean;
  email: boolean;
  inAppAdjustable: boolean;
  emailAdjustable: boolean;
}
