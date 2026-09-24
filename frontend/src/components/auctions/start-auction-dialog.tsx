"use client";

import { useQueryClient } from "@tanstack/react-query";
import { GavelIcon } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { describedBy, FormField } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import { errorMessage } from "@/lib/api/problem";
import { auctionsApi } from "@/lib/auctions/api";
import { auctionKeys } from "@/lib/auctions/hooks";
import type { OwnerAd } from "@/lib/listings/types";

const DURATIONS = [
  { minutes: 60, label: "1 hour" },
  { minutes: 24 * 60, label: "1 day" },
  { minutes: 3 * 24 * 60, label: "3 days" },
  { minutes: 7 * 24 * 60, label: "7 days" },
];

const roundTo = (value: number, step: number) => Math.max(step, Math.round(value / step) * step);

/** Auction a live ad: starting price, an optional secret reserve, the smallest raise, and how long. */
export function StartAuctionDialog({ ad }: { ad: OwnerAd }) {
  const queryClient = useQueryClient();
  const router = useRouter();
  const [open, setOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const [form, setForm] = useState({
    startPrice: String(roundTo(ad.price * 0.8, 10_000)),
    reservePrice: "",
    minIncrement: String(roundTo(ad.price * 0.01, 1_000)),
    durationMinutes: String(3 * 24 * 60),
  });

  // A reserve under the starting bid would be met by the first bid: say so before sending.
  const reserveProblem = form.reservePrice && Number(form.reservePrice) < Number(form.startPrice)
    ? "The reserve can't be lower than the starting bid." : undefined;

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (reserveProblem) return;
    setBusy(true);
    try {
      await auctionsApi.create({
        adId: ad.id,
        startPrice: Number(form.startPrice),
        reservePrice: form.reservePrice ? Number(form.reservePrice) : undefined,
        minIncrement: Number(form.minIncrement),
        durationMinutes: Number(form.durationMinutes),
      });
      void queryClient.invalidateQueries({ queryKey: auctionKeys.all });
      toast.success("Your auction is live", {
        action: { label: "View", onClick: () => router.push(`/ads/${ad.slug}`) },
      });
      setOpen(false);
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild>
        <Button variant="outline" size="sm"><GavelIcon /> Auction</Button>
      </DialogTrigger>
      <DialogContent>
        <DialogTitle>Auction this vehicle</DialogTitle>
        <DialogDescription>
          Buyers bid on the ad page until the time runs out. A reserve is the lowest price you&apos;ll sell for; buyers only see
          whether it has been met. <Link href={`/ads/${ad.slug}`} className="text-primary hover:underline">{ad.title}</Link>
        </DialogDescription>
        <form onSubmit={submit} className="grid gap-4 sm:grid-cols-2">
          <FormField id="auction-start" label={`Starting bid (${ad.currency})`}>
            <Input id="auction-start" type="number" min={1} required value={form.startPrice}
              onChange={(event) => setForm({ ...form, startPrice: event.target.value })} />
          </FormField>
          <FormField id="auction-reserve" label={`Reserve (${ad.currency}, optional)`} error={reserveProblem}>
            <Input type="number" min={1} value={form.reservePrice}
              {...describedBy("auction-reserve", reserveProblem)}
              onChange={(event) => setForm({ ...form, reservePrice: event.target.value })} />
          </FormField>
          <FormField id="auction-increment" label={`Smallest raise (${ad.currency})`}>
            <Input id="auction-increment" type="number" min={1} required value={form.minIncrement}
              onChange={(event) => setForm({ ...form, minIncrement: event.target.value })} />
          </FormField>
          <FormField id="auction-duration" label="Runs for">
            <NativeSelect id="auction-duration" value={form.durationMinutes}
              onChange={(event) => setForm({ ...form, durationMinutes: event.target.value })}>
              {DURATIONS.map((duration) => <option key={duration.minutes} value={duration.minutes}>{duration.label}</option>)}
            </NativeSelect>
          </FormField>
          <Button type="submit" pending={busy} disabled={Boolean(reserveProblem)} className="sm:col-span-2">
            Start the auction
          </Button>
        </form>
      </DialogContent>
    </Dialog>
  );
}
