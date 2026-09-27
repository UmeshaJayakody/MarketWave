"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { CarFrontIcon, HandshakeIcon } from "lucide-react";
import Link from "next/link";
import { useState, type FormEvent } from "react";
import { toast } from "sonner";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { EmptyState } from "@/components/ui/empty-state";
import { FormField } from "@/components/ui/form-field";
import { OptionCard } from "@/components/ui/option-card";
import { Price } from "@/components/ui/price";
import { QueryState } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage } from "@/lib/api/problem";
import { listingsApi } from "@/lib/listings/api";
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
  // Shown in the dialog, next to what to change, rather than in a toast that goes away.
  const [problem, setProblem] = useState<string>();
  const ads = useQuery({ queryKey: ["ads", "mine", "ACTIVE"], queryFn: () => listingsApi.mine("ACTIVE", null, 50), enabled: open });

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (!adId) {
      setProblem("Choose the vehicle to offer.");
      return;
    }
    setBusy(true);
    setProblem(undefined);
    try {
      await wantedApi.offer(request.id, adId, message.trim());
      void queryClient.invalidateQueries({ queryKey: wantedKeys.all });
      toast.success("Offer sent. The buyer can message you from the ad.");
      setOpen(false);
    } catch (error) {
      setProblem(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={(next) => {
      setOpen(next);
      if (!next) setProblem(undefined);
    }}>
      <DialogTrigger asChild>
        <Button><HandshakeIcon /> Offer a vehicle</Button>
      </DialogTrigger>
      <DialogContent>
        <DialogTitle>Offer one of your vehicles</DialogTitle>
        <DialogDescription>The buyer gets your ad with your message and can chat with you from it.</DialogDescription>
        <QueryState query={ads} loading={<Skeleton className="h-32" />}
          isEmpty={(page) => page.items.length === 0}
          empty={
            <EmptyState icon={<CarFrontIcon />} title="No live ads to offer" className="py-8"
              action={<Button asChild variant="outline"><Link href="/sell">Post an ad</Link></Button>}>
              Once one of your ads is live, you can offer it here.
            </EmptyState>
          }>
          {(page) => (
            <form method="post" onSubmit={submit} noValidate className="flex flex-col gap-4">
              <fieldset aria-describedby={problem ? "offer-problem" : undefined}
                className="-mx-1 flex max-h-64 flex-col gap-2 overflow-y-auto px-1 py-1">
                <legend className="caps pb-2 text-muted-foreground">Which vehicle?</legend>
                {page.items.map((ad) => (
                  <OptionCard key={ad.id} name="offer-ad" value={ad.id} checked={adId === ad.id}
                    onChange={() => {
                      setAdId(ad.id);
                      setProblem(undefined);
                    }}
                    label={<span className="line-clamp-1">{ad.title}</span>}
                    aside={<Price amount={ad.price} currency={ad.currency} size="sm" />} />
                ))}
              </fieldset>
              <FormField id="offer-message" label="Message (optional)" hint="Up to 500 characters.">
                <Textarea id="offer-message" rows={3} maxLength={500} value={message} aria-describedby="offer-message-hint"
                  onChange={(event) => setMessage(event.target.value)} />
              </FormField>
              {problem && <Alert id="offer-problem" variant="error">{problem}</Alert>}
              <Button type="submit" pending={busy}>Send offer</Button>
            </form>
          )}
        </QueryState>
      </DialogContent>
    </Dialog>
  );
}
