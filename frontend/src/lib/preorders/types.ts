export type PreorderStatus = "NEW" | "CONTACTED" | "ACCEPTED" | "REJECTED" | "CANCELLED";

/** Which side of the reservation the viewer is on. */
export type PreorderRole = "BUYER" | "SELLER";

export interface PreorderSetting {
  adId: string;
  enabled: boolean;
  /** What the seller wants buyers to know, e.g. "Arriving next month". */
  note: string | null;
}

export interface Preorder {
  id: string;
  adId: string;
  title: string;
  slug: string;
  imageUrl: string | null;
  role: PreorderRole;
  buyerName: string;
  phone: string;
  message: string | null;
  offerAmount: number | null;
  currency: string | null;
  status: PreorderStatus;
  /** The statuses the viewer may move it to next. */
  moves: PreorderStatus[];
  createdAt: string;
  updatedAt: string;
}

export interface PreorderNote {
  id: string;
  mine: boolean;
  /** "You", "Seller", or the buyer's name. */
  from: string;
  body: string;
  sentAt: string;
}

export interface PreorderDetail {
  preorder: Preorder;
  messages: PreorderNote[];
}

export interface NewPreorder {
  adId: string;
  phone: string;
  message?: string;
  offerAmount?: number;
}
