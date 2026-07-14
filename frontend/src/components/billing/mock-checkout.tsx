"use client";

import { FlaskConicalIcon } from "lucide-react";
import { useRouter, useSearchParams } from "next/navigation";
import { useState } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Card, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage } from "@/lib/api/problem";
import { billingApi } from "@/lib/billing/api";
import { usePayment } from "@/lib/billing/hooks";
import { formatPrice } from "@/lib/listings/format";

/**
 * The mock gateway's checkout (local development only). Paying or declining here sends the
 * same signed notification PayHere would, through the same code on the server.
 */
export function MockCheckout() {
  const router = useRouter();
  const paymentId = useSearchParams().get("payment");
  const payment = usePayment(paymentId);
  const [busy, setBusy] = useState(false);

  const finish = async (succeed: boolean) => {
    if (!paymentId) return;
    setBusy(true);
    try {
      await billingApi.testResult(paymentId, succeed);
      router.replace(`/billing/return?payment=${paymentId}`);
    } catch (error) {
      toast.error(errorMessage(error));
      setBusy(false);
    }
  };

  if (!payment.data) return <Skeleton className="mx-auto h-64 max-w-md" />;
  const { data } = payment;

  return (
    <Card className="mx-auto w-full max-w-md gap-5">
      <CardHeader>
        <p className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wide text-warning">
          <FlaskConicalIcon className="size-4" /> Test checkout: no money moves
        </p>
        <CardTitle>Pay {formatPrice(data.amount, data.currency)}</CardTitle>
        <CardDescription>{data.quantity === 1 ? "1 ad slot" : `${data.quantity} ad slots`} from MarketWave</CardDescription>
      </CardHeader>
      {data.status === "PENDING" ? (
        <div className="grid gap-2">
          <Button onClick={() => finish(true)} disabled={busy}>Pay {formatPrice(data.amount, data.currency)}</Button>
          <Button variant="outline" onClick={() => finish(false)} disabled={busy}>Decline the card</Button>
        </div>
      ) : (
        <Button variant="outline" onClick={() => router.replace(`/billing/return?payment=${data.id}`)}>This payment has ended</Button>
      )}
    </Card>
  );
}
