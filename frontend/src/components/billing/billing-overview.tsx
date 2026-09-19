"use client";

import { ReceiptIcon } from "lucide-react";
import { useSearchParams } from "next/navigation";
import { Alert } from "@/components/ui/alert";
import { Card, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { BlockHeading } from "@/components/ui/headings";
import { QueryError } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { StatusBadge, type StatusTone } from "@/components/ui/status-badge";
import { useEntitlements, usePayments, usePrices } from "@/lib/billing/hooks";
import type { CategoryEntitlement, PaymentStatus, PriceList } from "@/lib/billing/types";
import { formatPrice } from "@/lib/listings/format";
import { useTaxonomy } from "@/lib/listings/hooks";
import { cn } from "@/lib/utils";
import { BuySlotsDialog } from "./buy-slots-dialog";

const PAYMENT_STATUS: Record<PaymentStatus, { label: string; tone: StatusTone }> = {
  SUCCEEDED: { label: "Paid", tone: "live" },
  PENDING: { label: "Pending", tone: "waiting" },
  FAILED: { label: "Failed", tone: "attention" },
  CANCELLED: { label: "Cancelled", tone: "stopped" },
};

const monthName = (iso: string) => new Date(`${iso}T00:00:00Z`).toLocaleDateString("en", { month: "long", timeZone: "UTC" });

function termsFor(prices: PriceList, categoryId: number) {
  return prices.categories.find((terms) => terms.categoryId === categoryId) ?? prices.defaults;
}

/** Free ads left this month, paid slots and their prices, per category; and past payments. */
export function BillingOverview() {
  const params = useSearchParams();
  const focusCategory = Number(params.get("category")) || null;
  const taxonomy = useTaxonomy();
  const entitlements = useEntitlements();
  const prices = usePrices();
  const payments = usePayments();

  const failed = [taxonomy, entitlements, prices].find((query) => query.isError);
  if (failed) {
    return (
      <QueryError error={failed.error} retrying={failed.isFetching}
        retry={() => [taxonomy, entitlements, prices].filter((query) => query.isError).forEach((query) => void query.refetch())} />
    );
  }
  if (!taxonomy.data || !entitlements.data || !prices.data) {
    return <Skeleton className="h-96 rounded-xl" aria-busy />;
  }
  const { categories } = taxonomy.data;
  const name = (id: number) => categories.find((category) => category.id === id)?.name ?? `Category ${id}`;
  const rows: CategoryEntitlement[] = categories.map((category) =>
    entitlements.data.categories.find((row) => row.categoryId === category.id) ?? {
      categoryId: category.id,
      freeAdsPerMonth: termsFor(prices.data, category.id).freeAdsPerMonth,
      freeUsed: 0,
      credits: 0,
      slotPrice: termsFor(prices.data, category.id).slotPrice,
      currency: termsFor(prices.data, category.id).currency,
      waitingAds: [],
    },
  );
  const waiting = rows.filter((row) => row.waitingAds.length > 0);

  return (
    <div className="flex flex-col gap-6">
      <BlockHeading title="Ad slots and billing"
        description="Every ad needs a slot. You get free ones each month; after that, buy slots for the category. Free ads reset on the 1st." />

      {waiting.map((row) => (
        <Alert key={row.categoryId}>
          {row.waitingAds.length === 1 ? "1 ad is" : `${row.waitingAds.length} ads are`} waiting for a slot in{" "}
          {name(row.categoryId).toLowerCase()}. Buy slots and {row.waitingAds.length === 1 ? "it goes" : "they go"} to review straight away.
        </Alert>
      ))}

      <Card className="gap-0 p-0">
        <CardHeader className="p-6">
          <CardTitle>{monthName(entitlements.data.month)}</CardTitle>
          <CardDescription>Free ads used this month, and paid slots you have left.</CardDescription>
        </CardHeader>
        <div className="overflow-x-auto">
          <table className="w-full text-sm">
            <thead>
              <tr className="caps border-y bg-subtle text-left text-muted-foreground">
                <th scope="col" className="px-6 py-3 font-bold">Category</th>
                <th scope="col" className="px-3 py-3 font-bold">Free this month</th>
                <th scope="col" className="px-3 py-3 font-bold">Paid slots</th>
                <th scope="col" className="px-3 py-3 font-bold">Per slot</th>
                <th scope="col" className="px-6 py-3"><span className="sr-only">Buy</span></th>
              </tr>
            </thead>
            <tbody className="divide-y">
              {rows.map((row) => {
                const left = Math.max(row.freeAdsPerMonth - row.freeUsed, 0);
                return (
                  <tr key={row.categoryId} className={cn(row.categoryId === focusCategory && "bg-primary/5")}>
                    <th scope="row" className="px-6 py-3 text-left font-medium">{name(row.categoryId)}</th>
                    <td className="px-3 py-3">
                      <span className={cn(left === 0 && "text-destructive")}>{left} of {row.freeAdsPerMonth} left</span>
                    </td>
                    <td className="px-3 py-3">{row.credits}</td>
                    <td className="px-3 py-3">{formatPrice(row.slotPrice, row.currency)}</td>
                    <td className="px-6 py-3 text-right">
                      <BuySlotsDialog categoryId={row.categoryId} categoryName={name(row.categoryId)}
                        terms={termsFor(prices.data, row.categoryId)} defaultOpen={row.categoryId === focusCategory && row.waitingAds.length > 0} />
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </Card>

      <Card className="gap-0 p-0">
        <CardHeader className="p-6">
          <CardTitle>Payments</CardTitle>
        </CardHeader>
        {payments.isPending ? (
          <div className="flex flex-col gap-2 border-t px-6 py-4" aria-busy>
            <Skeleton className="h-6 w-full" />
            <Skeleton className="h-6 w-2/3" />
          </div>
        ) : payments.isError ? (
          <div className="border-t p-6">
            <QueryError error={payments.error} retry={() => payments.refetch()} retrying={payments.isFetching} />
          </div>
        ) : payments.data.length > 0 ? (
          <ul className="divide-y border-t">
            {payments.data.map((payment) => (
              <li key={payment.id} className="flex flex-wrap items-center gap-3 px-6 py-3 text-sm">
                <ReceiptIcon className="size-4 text-muted-foreground" />
                <span className="font-medium">
                  {payment.quantity === 1 ? "1 slot" : `${payment.quantity} slots`} · {name(payment.categoryId)}
                </span>
                <span className="text-muted-foreground">
                  {new Date(payment.createdAt).toLocaleDateString("en", { day: "numeric", month: "short", year: "numeric" })}
                </span>
                <span className="ml-auto font-semibold tabular-nums">{formatPrice(payment.amount, payment.currency)}</span>
                <StatusBadge tone={PAYMENT_STATUS[payment.status].tone}>{PAYMENT_STATUS[payment.status].label}</StatusBadge>
              </li>
            ))}
          </ul>
        ) : (
          <p className="border-t px-6 py-6 text-sm text-muted-foreground">No payments yet. Your free ads cover most sellers.</p>
        )}
      </Card>
    </div>
  );
}
