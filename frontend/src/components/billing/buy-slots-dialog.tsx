"use client";

import { CreditCardIcon } from "lucide-react";
import { useState } from "react";
import { toast } from "sonner";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { OptionCard } from "@/components/ui/option-card";
import { errorMessage } from "@/lib/api/problem";
import { billingApi, goToCheckout } from "@/lib/billing/api";
import { useBillingCountry } from "@/lib/billing/hooks";
import type { SlotPack, Terms } from "@/lib/billing/types";
import { formatPrice } from "@/lib/listings/format";
import { uuid } from "@/lib/uuid";

/** Pick a pack for one category, then go to the payment page. */
export function BuySlotsDialog({ categoryId, categoryName, terms, defaultOpen = false }: {
  categoryId: number;
  categoryName: string;
  terms: Terms;
  defaultOpen?: boolean;
}) {
  const country = useBillingCountry();
  const [open, setOpen] = useState(defaultOpen);
  const [pack, setPack] = useState<SlotPack>("SLOTS_1");
  const [busy, setBusy] = useState(false);
  // One key per purchase attempt: a retry or double click returns the same payment.
  const [attempt, setAttempt] = useState(uuid);

  const pay = async () => {
    setBusy(true);
    try {
      const { payment, checkout } = await billingApi.checkout(attempt, categoryId, pack, country);
      if (checkout) {
        goToCheckout(checkout);
        return;
      }
      toast.info(payment.status === "SUCCEEDED" ? "That purchase already went through." : "That payment has already ended.");
      setBusy(false);
    } catch (error) {
      toast.error(errorMessage(error));
      setBusy(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild>
        <Button size="sm" variant="outline"><CreditCardIcon /> Buy slots</Button>
      </DialogTrigger>
      <DialogContent>
        <DialogTitle>Ad slots for {categoryName.toLowerCase()}</DialogTitle>
        <DialogDescription>
          One slot publishes one ad for its full listing period. Slots don&apos;t expire, and ads waiting for one go to review as soon as you pay.
        </DialogDescription>
        <div role="radiogroup" aria-label="Pack" className="grid gap-2">
          {terms.packs.map((option) => (
            <OptionCard key={option.pack} name="pack" value={option.pack} checked={pack === option.pack}
              onChange={() => {
                setPack(option.pack);
                setAttempt(uuid());
              }}
              label={option.quantity === 1 ? "1 slot" : `${option.quantity} slots`}
              description={`${formatPrice(option.price / option.quantity, terms.currency)} per slot`}
              aside={<>
                {option.discountPercent > 0 && <Badge variant="success">Save {option.discountPercent}%</Badge>}
                <span className="font-semibold tabular-nums">{formatPrice(option.price, terms.currency)}</span>
              </>} />
          ))}
        </div>
        <Button onClick={pay} pending={busy}>Continue to payment</Button>
        <p className="text-center text-xs text-muted-foreground">Card and wallet payments by PayHere.</p>
      </DialogContent>
    </Dialog>
  );
}
