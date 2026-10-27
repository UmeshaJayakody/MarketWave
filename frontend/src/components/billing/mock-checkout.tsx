"use client";

import { FlaskConicalIcon } from "lucide-react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { useState } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Card, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { EmptyState } from "@/components/ui/empty-state";
import { QueryState } from "@/components/ui/query-state";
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
  const [busy, setBusy] = useState<"pay" | "decline" | null>(null);

  const finish = async (succeed: boolean) => {
    if (!paymentId) return;
    setBusy(succeed ? "pay" : "decline");
    try {
      await billingApi.testResult(paymentId, succeed);
      router.replace(`/billing/return?payment=${paymentId}`);
    } catch (error) {
      toast.error(errorMessage(error));
      setBusy(null);
    }
  };

  if (!paymentId) {
    return (
      <EmptyState className="mx-auto max-w-md" title="This checkout link has no payment in it"
        action={<Button asChild variant="outline"><Link href="/seller/billing">Back to billing</Link></Button>}>
        Start again from the billing page.
      </EmptyState>
    );
  }

  return (
    <div className="mx-auto w-full max-w-md">
      <QueryState query={payment} loading={<Skeleton className="h-64 w-full rounded-xl" />}>
        {(data) => (
          <Card className="gap-5">
            <CardHeader>
              <p className="caps flex items-center gap-2 text-warning">
                <FlaskConicalIcon className="size-4" /> Test checkout: no money moves
              </p>
              <CardTitle>Pay {formatPrice(data.amount, data.currency)}</CardTitle>
              <CardDescription>{data.quantity === 1 ? "1 ad slot" : `${data.quantity} ad slots`} from MarketWave</CardDescription>
            </CardHeader>
            {data.status === "PENDING" ? (
              <div className="grid gap-2">
                <Button onClick={() => finish(true)} pending={busy === "pay"} disabled={busy !== null}>Pay {formatPrice(data.amount, data.currency)}</Button>
                <Button variant="outline" onClick={() => finish(false)} pending={busy === "decline"} disabled={busy !== null}>Decline the card</Button>
              </div>
            ) : (
              <Button variant="outline" onClick={() => router.replace(`/billing/return?payment=${data.id}`)}>This payment has ended: see the result</Button>
            )}
          </Card>
        )}
      </QueryState>
    </div>
  );
}
