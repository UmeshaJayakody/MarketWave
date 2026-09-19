"use client";

import { useQueryClient } from "@tanstack/react-query";
import { CircleCheckIcon, CircleXIcon, ClockIcon, LoaderCircleIcon, RotateCcwIcon, SearchXIcon } from "lucide-react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useEffect, type ReactNode } from "react";
import { Button } from "@/components/ui/button";
import { errorMessage, isApiError } from "@/lib/api/problem";
import { billingKeys, usePayment } from "@/lib/billing/hooks";
import { formatPrice } from "@/lib/listings/format";
import { cn } from "@/lib/utils";

/** One outcome of a payment: an icon, what happened, and what to do next. */
function Outcome({ icon, tone, title, children, actions, busy }: {
  icon: ReactNode;
  tone: "working" | "good" | "bad" | "neutral";
  title: string;
  children?: ReactNode;
  actions?: ReactNode;
  busy?: boolean;
}) {
  return (
    <section role="status" aria-busy={busy || undefined}
      className="mx-auto flex max-w-md flex-col items-center gap-3 rounded-xl border bg-card px-6 py-10 text-center">
      <span aria-hidden className={cn("[&_svg]:size-11", {
        "text-primary": tone === "working", "text-success": tone === "good", "text-destructive": tone === "bad", "text-muted-foreground": tone === "neutral",
      })}>{icon}</span>
      <h1 className="heading">{title}</h1>
      {children && <p className="text-sm text-muted-foreground">{children}</p>}
      {actions && <div className="flex flex-wrap justify-center gap-2 pt-2">{actions}</div>}
    </section>
  );
}

const billingLink = <Button asChild variant="outline"><Link href="/seller/billing">Back to billing</Link></Button>;

/**
 * Where the gateway sends the buyer back. Coming back proves nothing (anyone can open this
 * URL), so the page waits for the server, which only trusts PayHere's signed notification;
 * after about two minutes it stops waiting and offers a refresh instead.
 */
export function PaymentReturn() {
  const params = useSearchParams();
  const queryClient = useQueryClient();
  const id = params.get("payment");
  const payment = usePayment(id);
  const cancelled = params.get("cancelled") === "1";
  const status = payment.data?.status;

  useEffect(() => {
    if (status && status !== "PENDING") void queryClient.invalidateQueries({ queryKey: billingKeys.all });
  }, [status, queryClient]);

  if (!id) {
    return (
      <Outcome icon={<SearchXIcon />} tone="neutral" title="This link has no payment in it" actions={billingLink}>
        Your payments and their status are on the billing page.
      </Outcome>
    );
  }
  if (payment.isError) {
    const missing = isApiError(payment.error) && payment.error.status === 404;
    return (
      <Outcome icon={<SearchXIcon />} tone="neutral" title={missing ? "We couldn't find that payment" : "We couldn't check this payment"}
        actions={<>
          {!missing && <Button onClick={() => payment.refetch()} pending={payment.isFetching}><RotateCcwIcon /> Try again</Button>}
          {billingLink}
        </>}>
        {missing ? "It may belong to another account. Your own payments are on the billing page." : errorMessage(payment.error)}
      </Outcome>
    );
  }
  if (!payment.data) {
    return <Outcome icon={<LoaderCircleIcon className="motion-safe:animate-spin" />} tone="working" title="Confirming your payment…" busy>This takes a few seconds.</Outcome>;
  }

  const { data } = payment;
  if (data.status === "PENDING" && cancelled) {
    return (
      <Outcome icon={<CircleXIcon />} tone="neutral" title="Payment cancelled" actions={billingLink}>
        Nothing was charged. You can buy slots again from billing whenever you are ready.
      </Outcome>
    );
  }
  if (data.status === "PENDING" && payment.stillPending) {
    return (
      <Outcome icon={<ClockIcon />} tone="neutral" title="Still processing"
        actions={<>
          <Button onClick={() => payment.refetch()} pending={payment.isFetching}><RotateCcwIcon /> Check again</Button>
          {billingLink}
        </>}>
        The payment gateway hasn&apos;t confirmed this payment yet. Your slots are added the moment it does; check again in a
        few minutes, or see the billing page later.
      </Outcome>
    );
  }
  if (data.status === "PENDING") {
    return <Outcome icon={<LoaderCircleIcon className="motion-safe:animate-spin" />} tone="working" title="Confirming your payment…" busy>This takes a few seconds.</Outcome>;
  }
  if (data.status === "SUCCEEDED") {
    return (
      <Outcome icon={<CircleCheckIcon />} tone="good" title="Payment received"
        actions={<>
          <Button asChild><Link href="/seller/ads">Go to my ads</Link></Button>
          {billingLink}
        </>}>
        {formatPrice(data.amount, data.currency)} for {data.quantity === 1 ? "1 ad slot" : `${data.quantity} ad slots`}. Ads that
        were waiting for a slot are on their way to review.
      </Outcome>
    );
  }
  return (
    <Outcome icon={<CircleXIcon />} tone="bad" title="Payment didn't go through" actions={billingLink}>
      {data.failureReason ?? "Nothing was charged."} You can try again from billing.
    </Outcome>
  );
}
