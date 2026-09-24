"use client";

import { useQueryClient } from "@tanstack/react-query";
import { CircleCheckIcon, GavelIcon, TimerIcon } from "lucide-react";
import Link from "next/link";
import { useState, type FormEvent } from "react";
import { toast } from "sonner";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Input } from "@/components/ui/input";
import { Price } from "@/components/ui/price";
import { RelativeTime } from "@/components/ui/relative-time";
import { errorMessage, isApiError } from "@/lib/api/problem";
import { auctionsApi } from "@/lib/auctions/api";
import { auctionKeys, useAuctionForAd, useNow } from "@/lib/auctions/hooks";
import { FINAL_MINUTES_MS, timeLeft } from "@/lib/auctions/time";
import type { Auction } from "@/lib/auctions/types";
import { loginUrl } from "@/lib/auth/redirect";
import { useAuthStore } from "@/lib/auth/store";
import { formatPrice } from "@/lib/listings/format";
import { uuid } from "@/lib/uuid";
import { cn } from "@/lib/utils";

const OUTCOME: Record<NonNullable<Auction["outcome"]>, string> = {
  SOLD: "Sold",
  RESERVE_NOT_MET: "Ended below the reserve",
  NO_BIDS: "Ended without bids",
};

function BidForm({ auction, adId }: { auction: Auction; adId: string }) {
  const queryClient = useQueryClient();
  const [amount, setAmount] = useState(String(auction.minimumBid));
  const [busy, setBusy] = useState(false);
  // Why the last bid didn't go through, next to the box (until the bidder changes it or bids again).
  const [problem, setProblem] = useState<string | null>(null);
  // One id per bid the person means to place: a retry after a timeout cannot bid twice.
  const [clientBidId, setClientBidId] = useState(uuid);
  // Follow the minimum when someone else bids, unless the bidder has typed more.
  const [seenMinimum, setSeenMinimum] = useState(auction.minimumBid);
  if (seenMinimum !== auction.minimumBid) {
    setSeenMinimum(auction.minimumBid);
    if (Number(amount) < auction.minimumBid) setAmount(String(auction.minimumBid));
  }

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (Number(amount) < auction.minimumBid) {
      setProblem(`Bid at least ${formatPrice(auction.minimumBid, auction.currency)}.`);
      return;
    }
    setBusy(true);
    setProblem(null);
    try {
      await auctionsApi.bid(auction.id, Number(amount), clientBidId);
      toast.success("You're the highest bidder");
      setClientBidId(uuid());
    } catch (error) {
      setProblem(errorMessage(error));
      if (isApiError(error) && error.code !== "BID_CONFLICT") setClientBidId(uuid());
    } finally {
      setBusy(false);
      void queryClient.invalidateQueries({ queryKey: auctionKeys.forAd(adId) });
    }
  };

  return (
    <form onSubmit={submit} noValidate className="flex flex-col gap-2">
      <div className="flex gap-2">
        <Input
          aria-label={`Your bid (${auction.currency})`}
          type="number"
          inputMode="numeric"
          min={auction.minimumBid}
          step={1}
          required
          value={amount}
          aria-invalid={problem ? true : undefined}
          aria-describedby={problem ? "bid-problem" : "bid-hint"}
          onChange={(event) => {
            setAmount(event.target.value);
            setClientBidId(uuid());
            setProblem(null);
          }}
        />
        <Button type="submit" pending={busy} className="shrink-0">
          <GavelIcon /> Place bid
        </Button>
      </div>
      {problem ? (
        <p id="bid-problem" role="alert" className="text-xs text-destructive">{problem}</p>
      ) : (
        <p id="bid-hint" className="text-xs text-muted-foreground">
          At least {formatPrice(auction.minimumBid, auction.currency)}. A bid in the last 2 minutes extends the auction.
        </p>
      )}
    </form>
  );
}

/** The ad's auction, live: current bid, countdown, a bid form, and the latest bids. Nothing if it has none. */
export function AuctionPanel({ adId, adPath }: { adId: string; adPath: string }) {
  const status = useAuthStore((state) => state.status);
  const { data: auction } = useAuctionForAd(adId);
  const now = useNow();
  const queryClient = useQueryClient();

  if (!auction || auction.phase === "CANCELLED") return null;
  // The server closes auctions on a schedule; show it ended as soon as the clock says so.
  const ended = auction.phase === "ENDED" || (auction.phase === "LIVE" && Date.parse(auction.endsAt) <= now);
  const upcoming = auction.phase === "UPCOMING" && Date.parse(auction.startsAt) > now;
  const final = !ended && !upcoming && Date.parse(auction.endsAt) - now < FINAL_MINUTES_MS;

  return (
    <Card role="region" aria-label="Auction" className="gap-4 border-primary/40">
      <div className="flex items-center justify-between gap-2">
        <span className="flex items-center gap-2 font-semibold"><GavelIcon className="size-5 text-primary" /> Auction</span>
        {ended ? (
          <Badge variant="secondary">{auction.outcome ? OUTCOME[auction.outcome] : "Ended"}</Badge>
        ) : upcoming ? (
          <Badge variant="outline">Starts in {timeLeft(auction.startsAt, now)}</Badge>
        ) : (
          <Badge variant={final ? "destructive" : "success"} className="tabular-nums">
            <TimerIcon /> {timeLeft(auction.endsAt, now)} left
          </Badge>
        )}
      </div>

      <div>
        <p className="text-sm text-muted-foreground">
          {auction.bidCount === 0 ? "Starting bid" : ended && auction.outcome === "SOLD" ? "Winning bid" : "Highest bid"}
        </p>
        <p><Price amount={auction.currentPrice ?? auction.startPrice} currency={auction.currency} size="xl" /></p>
        <p className="text-sm text-muted-foreground">
          {auction.bidCount === 1 ? "1 bid" : `${auction.bidCount} bids`}
          {" · "}
          {!auction.hasReserve ? "No reserve" : auction.reserveMet ? "Reserve met" : "Reserve not met yet"}
        </p>
      </div>

      {auction.youLead && (
        <p className="flex items-center gap-2 rounded-md bg-success/10 px-3 py-2 text-sm font-medium text-success">
          <CircleCheckIcon className="size-4" />
          {ended && auction.outcome === "SOLD" ? "You won this auction" : "You're the highest bidder"}
        </p>
      )}

      {!ended && !upcoming && (
        auction.youSell ? (
          <div className="flex items-center justify-between gap-2 text-sm text-muted-foreground">
            This is your auction.
            {auction.bidCount === 0 && (
              <ConfirmDialog trigger={<Button variant="outline" size="sm">Cancel auction</Button>}
                title="Cancel this auction?" confirmLabel="Cancel auction" destructive
                description="The ad stays live at its price. You can start a new auction later."
                onConfirm={async () => {
                  try {
                    await auctionsApi.cancel(auction.id);
                    void queryClient.invalidateQueries({ queryKey: auctionKeys.all });
                    toast.success("Auction cancelled");
                  } catch (error) {
                    toast.error(errorMessage(error));
                  }
                }} />
            )}
          </div>
        ) : status === "authenticated" ? (
          !auction.youLead && <BidForm auction={auction} adId={adId} />
        ) : (
          <Button asChild variant="secondary"><Link href={loginUrl(adPath)}><GavelIcon /> Sign in to bid</Link></Button>
        )
      )}

      {auction.bids.length > 0 && (
        <div>
          <p className="caps pb-1 text-muted-foreground">Latest bids</p>
          <ul aria-label="Latest bids" className="divide-y text-sm">
            {auction.bids.slice(0, 5).map((bid) => (
              <li key={`${bid.amount}-${bid.placedAt}`} className="flex items-center justify-between gap-2 py-1.5">
                <span className={cn(bid.mine && "font-semibold")}>{bid.bidder}</span>
                <span className="flex items-center gap-3">
                  <span className="text-xs text-muted-foreground"><RelativeTime iso={bid.placedAt} /></span>
                  <span className="font-medium tabular-nums">{formatPrice(bid.amount, auction.currency)}</span>
                </span>
              </li>
            ))}
          </ul>
        </div>
      )}
    </Card>
  );
}
