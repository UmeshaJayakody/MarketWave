"use client";

import { CircleCheckIcon, CircleXIcon, LoaderCircleIcon } from "lucide-react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useEffect } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { Card, CardDescription, CardTitle } from "@/components/ui/card";
import { billingKeys, usePayment } from "@/lib/billing/hooks";
import { formatPrice } from "@/lib/listings/format";

/**
 * Where the gateway sends the buyer back. Coming back proves nothing (anyone can open this
 * URL), so the page waits for the server, which only trusts PayHere's signed notification.
 */
export function PaymentReturn() {
  const params = useSearchParams();
  const queryClient = useQueryClient();
  const payment = usePayment(params.get("payment"));
  const cancelled = params.get("cancelled") === "1";
  const status = payment.data?.status;

  useEffect(() => {
    if (status && status !== "PENDING") void queryClient.invalidateQueries({ queryKey: billingKeys.all });
  }, [status, queryClient]);

  if (payment.isError) {
    return <Card className="mx-auto max-w-md"><CardTitle>We couldn&apos;t find that payment.</CardTitle></Card>;
  }
  if (!payment.data || (status === "PENDING" && !cancelled)) {
    return (
      <Card className="mx-auto max-w-md items-center gap-3 text-center" role="status">
        <LoaderCircleIcon className="size-10 animate-spin text-primary" />
        <CardTitle>Confirming your payment…</CardTitle>
        <CardDescription>This takes a few seconds.</CardDescription>
      </Card>
    );
  }
  const { data } = payment;
  if (data.status === "SUCCEEDED") {
    return (
      <Card className="mx-auto max-w-md items-center gap-3 text-center">
        <CircleCheckIcon className="size-12 text-success" />
        <CardTitle>Payment received</CardTitle>
        <CardDescription>
          {formatPrice(data.amount, data.currency)} for {data.quantity === 1 ? "1 ad slot" : `${data.quantity} ad slots`}.
          Ads that were waiting for a slot are on their way to review.
        </CardDescription>
        <div className="flex flex-wrap justify-center gap-2 pt-2">
          <Button asChild><Link href="/seller/ads">Go to my ads</Link></Button>
          <Button asChild variant="outline"><Link href="/seller/billing">Billing</Link></Button>
        </div>
      </Card>
    );
  }
  return (
    <Card className="mx-auto max-w-md items-center gap-3 text-center">
      <CircleXIcon className="size-12 text-destructive" />
      <CardTitle>{cancelled && data.status === "PENDING" ? "Payment cancelled" : "Payment didn't go through"}</CardTitle>
      <CardDescription>{data.failureReason ?? "Nothing was charged."} You can try again from billing.</CardDescription>
      <Button asChild variant="outline"><Link href="/seller/billing">Back to billing</Link></Button>
    </Card>
  );
}
