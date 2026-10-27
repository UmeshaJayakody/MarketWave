export type AuctionPhase = "UPCOMING" | "LIVE" | "ENDED" | "CANCELLED";
export type AuctionOutcome = "SOLD" | "RESERVE_NOT_MET" | "NO_BIDS";

export interface AuctionBid {
  amount: number;
  /** Shortened ("N***l"), or "You". */
  bidder: string;
  mine: boolean;
  placedAt: string;
}

/** An auction as the viewer sees it; the reserve price itself is never sent, only whether it is met. */
export interface Auction {
  id: string;
  adId: string;
  title: string;
  slug: string;
  imageUrl: string | null;
  currency: string;
  startPrice: number;
  minIncrement: number;
  hasReserve: boolean;
  reserveMet: boolean;
  startsAt: string;
  endsAt: string;
  phase: AuctionPhase;
  currentPrice: number | null;
  bidCount: number;
  leader: string | null;
  youLead: boolean;
  youSell: boolean;
  minimumBid: number;
  outcome: AuctionOutcome | null;
  bids: AuctionBid[];
}

/** Pushed to /topic/auctions/{id} by the WebSocket hub. */
export type AuctionEvent =
  | { type: "bid"; auctionId: string; amount: number; currency: string; bidCount: number; leader: string; endsAt: string }
  | { type: "auction-ended"; auctionId: string; outcome: AuctionOutcome; finalPrice: number | null };
