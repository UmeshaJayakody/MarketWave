"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { HandshakeIcon } from "lucide-react";
import Link from "next/link";
import { useState, type FormEvent } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { FormField } from "@/components/ui/form-field";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage } from "@/lib/api/problem";
import { listingsApi } from "@/lib/listings/api";
import { formatPrice } from "@/lib/listings/format";
import { wantedApi } from "@/lib/wanted/api";
import { wantedKeys } from "@/lib/wanted/hooks";
import type { WantedRequest } from "@/lib/wanted/types";

/** A seller offers one of their live ads to a buyer's request; the buyer is told straight away. */
export function OfferDialog({ request }: { request: WantedRequest }) {
  const queryClient = useQueryClient();
  const [open, setOpen] = useState(false);
  const [adId, setAdId] = useState<string>();
  const [message, setMessage] = useState("");
  const [busy, setBusy] = useState(false);
  const ads = useQuery({ queryKey: ["ads", "mine", "ACTIVE"], queryFn: () => listingsApi.mine("ACTIVE", null, 50), enabled: open });

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (!adId) return;
    setBusy(true);
    try {
      await wantedApi.offer(request.id, adId, message.trim());
      void queryClient.invalidateQueries({ queryKey: wantedKeys.all });
      toast.success("Offer sent. The buyer can message you from the ad.");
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
        <Button><HandshakeIcon /> Offer a vehicle</Button>
      </DialogTrigger>
      <DialogContent>
        <DialogTitle>Offer one of your vehicles</DialogTitle>
        <DialogDescription>The buyer gets your ad with your message and can chat with you from it.</DialogDescription>
        {!ads.data ? (
          <Skeleton className="h-32" />
        ) : ads.data.items.length === 0 ? (
          <p className="text-sm text-muted-foreground">
            You have no live ads to offer. <Link href="/sell" className="text-primary hover:underline">Post an ad</Link> first.
          </p>
        ) : (
          <form onSubmit={submit} className="flex flex-col gap-4">
            <fieldset className="flex max-h-64 flex-col gap-2 overflow-y-auto">
              <legend className="caps pb-2 text-muted-foreground">Which vehicle?</legend>
              {ads.data.items.map((ad) => (
                <label key={ad.id} className="flex cursor-pointer items-center gap-3 rounded-lg border p-2 text-sm has-[:checked]:border-primary">
                  <input type="radio" name="offer-ad" value={ad.id} checked={adId === ad.id} onChange={() => setAdId(ad.id)}
                    className="accent-[var(--primary)]" />
                  <span className="min-w-0 flex-1 truncate">{ad.title}</span>
                  <span className="shrink-0 font-semibold">{formatPrice(ad.price, ad.currency)}</span>
                </label>
              ))}
            </fieldset>
            <FormField id="offer-message" label="Message (optional)">
              <Textarea id="offer-message" rows={3} maxLength={500} value={message} onChange={(event) => setMessage(event.target.value)} />
            </FormField>
            <Button type="submit" disabled={busy || !adId}>{busy ? "Sending..." : "Send offer"}</Button>
          </form>
        )}
      </DialogContent>
    </Dialog>
  );
}
