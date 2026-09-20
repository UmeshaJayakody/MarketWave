"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState, type FormEvent } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Card, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { FormField } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import { QueryError } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage } from "@/lib/api/problem";
import { COUNTRIES } from "@/lib/auth/types";
import { billingApi } from "@/lib/billing/api";
import { billingKeys } from "@/lib/billing/hooks";
import type { PricingRule } from "@/lib/billing/types";
import { formatPrice } from "@/lib/listings/format";
import { useTaxonomy } from "@/lib/listings/hooks";

const CURRENCY: Record<string, string> = { LK: "LKR", IN: "INR", AE: "AED", AU: "AUD", GB: "GBP", US: "USD" };

/** "2026-08" for the month after this one: price changes take effect on the 1st. */
function nextMonth(): string {
  const now = new Date();
  const next = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth() + 1, 1));
  return next.toISOString().slice(0, 7);
}

/** Admins set free ads and slot prices per country and category, from a given month. */
export function PricingRules() {
  const queryClient = useQueryClient();
  const taxonomy = useTaxonomy();
  const rules = useQuery({ queryKey: billingKeys.rules, queryFn: billingApi.rules });
  const [form, setForm] = useState({ country: "LK", categoryId: "", month: nextMonth(), freeAdsPerMonth: "3", slotPrice: "" });
  const save = useMutation({
    mutationFn: billingApi.setRule,
    onSuccess: () => {
      toast.success("Pricing saved");
      void queryClient.invalidateQueries({ queryKey: billingKeys.all });
    },
    onError: (error) => toast.error(errorMessage(error)),
  });

  const categoryName = (id: number | null) =>
    id == null ? "All other categories" : (taxonomy.data?.categories.find((category) => category.id === id)?.name ?? `Category ${id}`);

  const submit = (event: FormEvent) => {
    event.preventDefault();
    save.mutate({
      country: form.country,
      categoryId: form.categoryId ? Number(form.categoryId) : null,
      effectiveFrom: `${form.month}-01`,
      freeAdsPerMonth: Number(form.freeAdsPerMonth),
      slotPrice: Number(form.slotPrice),
      currency: CURRENCY[form.country],
    });
  };

  const byCountry = new Map<string, PricingRule[]>();
  for (const rule of rules.data ?? []) byCountry.set(rule.country, [...(byCountry.get(rule.country) ?? []), rule]);

  return (
    <div className="flex flex-col gap-6">
      <Card className="gap-4">
        <CardHeader>
          <CardTitle>Set a price</CardTitle>
          <CardDescription>
            Takes effect on the 1st of the month you pick; the same month is edited in place. A category without its own
            price uses the country&apos;s &ldquo;all other categories&rdquo; one.
          </CardDescription>
        </CardHeader>
        <form onSubmit={submit} className="grid gap-4 sm:grid-cols-3">
          <FormField id="rule-country" label="Country">
            <NativeSelect id="rule-country" value={form.country} onChange={(event) => setForm({ ...form, country: event.target.value })}>
              {COUNTRIES.map((country) => <option key={country.code} value={country.code}>{country.name}</option>)}
            </NativeSelect>
          </FormField>
          <FormField id="rule-category" label="Category">
            <NativeSelect id="rule-category" value={form.categoryId} onChange={(event) => setForm({ ...form, categoryId: event.target.value })}>
              <option value="">All other categories</option>
              {taxonomy.data?.categories.map((category) => <option key={category.id} value={category.id}>{category.name}</option>)}
            </NativeSelect>
          </FormField>
          <FormField id="rule-month" label="From">
            <Input id="rule-month" type="month" required value={form.month} onChange={(event) => setForm({ ...form, month: event.target.value })} />
          </FormField>
          <FormField id="rule-free" label="Free ads a month">
            <Input id="rule-free" type="number" min={0} max={1000} required value={form.freeAdsPerMonth}
              onChange={(event) => setForm({ ...form, freeAdsPerMonth: event.target.value })} />
          </FormField>
          <FormField id="rule-price" label={`Price per slot (${CURRENCY[form.country]})`}>
            <Input id="rule-price" type="number" min={0.01} step={0.01} required value={form.slotPrice}
              onChange={(event) => setForm({ ...form, slotPrice: event.target.value })} />
          </FormField>
          <div className="flex items-end">
            <Button type="submit" pending={save.isPending}>Save price</Button>
          </div>
        </form>
      </Card>

      {rules.isPending ? (
        <Skeleton className="h-60 rounded-xl" aria-busy />
      ) : rules.isError ? (
        <QueryError error={rules.error} retry={() => rules.refetch()} retrying={rules.isFetching} />
      ) : (
        [...byCountry].map(([country, countryRules]) => (
          <Card key={country} className="gap-0 p-0">
            <CardHeader className="p-6">
              <CardTitle>{COUNTRIES.find((entry) => entry.code === country)?.name ?? country}</CardTitle>
            </CardHeader>
            <div className="overflow-x-auto">
              <table className="w-full min-w-[480px] text-sm tabular-nums">
                <thead>
                  <tr className="caps border-y bg-subtle text-left text-muted-foreground">
                    <th scope="col" className="px-6 py-3 font-bold">Category</th>
                    <th scope="col" className="px-3 py-3 font-bold">From</th>
                    <th scope="col" className="px-3 py-3 font-bold">Free a month</th>
                    <th scope="col" className="px-6 py-3 text-right font-bold">Per slot</th>
                  </tr>
                </thead>
                <tbody className="divide-y">
                  {countryRules.map((rule) => (
                    <tr key={rule.id}>
                      <th scope="row" className="px-6 py-2.5 text-left font-medium">{categoryName(rule.categoryId)}</th>
                      <td className="px-3 py-2.5">{rule.effectiveFrom.slice(0, 7)}</td>
                      <td className="px-3 py-2.5">{rule.freeAdsPerMonth}</td>
                      <td className="px-6 py-2.5 text-right">{formatPrice(rule.slotPrice, rule.currency)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </Card>
        ))
      )}
    </div>
  );
}
