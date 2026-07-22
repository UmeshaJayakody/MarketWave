import { api } from "@/lib/api/client";
import type { Auction, AuctionBid } from "./types";

export interface NewAuction {
  adId: string;
  startPrice: number;
  reservePrice?: number;
  minIncrement: number;
  durationMinutes: number;
}

export const auctionsApi = {
  live: () => api<Auction[]>("/api/v1/auctions", { auth: false }),
  get: (id: string) => api<Auction>(`/api/v1/auctions/${id}`),
  /** null when the ad has never been auctioned (204). */
  forAd: async (adId: string) => (await api<Auction | undefined>(`/api/v1/auctions/by-ad/${adId}`)) ?? null,
  mine: () => api<Auction[]>("/api/v1/auctions/mine"),
  create: (auction: NewAuction) => api<Auction>("/api/v1/auctions", { method: "POST", body: auction }),
  /** clientBidId makes it safe to retry: the same id returns the original bid. */
  bid: (id: string, amount: number, clientBidId: string) =>
    api<{ bid: AuctionBid; auction: Auction; created: boolean }>(`/api/v1/auctions/${id}/bids`, {
      method: "POST",
      body: { amount, clientBidId },
    }),
  cancel: (id: string) => api<Auction>(`/api/v1/auctions/${id}/cancel`, { method: "POST" }),
};
