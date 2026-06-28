"use client";

import { useId, useState } from "react";
import { formatPrice } from "@/lib/listings/format";

/** Monthly instalment of an amortised loan: P·r / (1 − (1 + r)^−n). */
export function monthlyPayment(principal: number, annualRatePercent: number, years: number): number {
  const months = years * 12;
  if (principal <= 0 || months <= 0) return 0;
  const rate = annualRatePercent / 100 / 12;
  return rate === 0 ? principal / months : (principal * rate) / (1 - (1 + rate) ** -months);
}

/** Interactive part of the finance block; the numbers never leave the browser. */
export function FinanceCalculator({
  interestRate,
  maxYears,
  downPaymentPercent,
  currency,
}: {
  interestRate: number;
  maxYears: number;
  downPaymentPercent: number;
  currency: string;
}) {
  const id = useId();
  const [price, setPrice] = useState(5_000_000);
  const [down, setDown] = useState(downPaymentPercent);
  const [years, setYears] = useState(Math.min(5, maxYears));
  const loan = price * (1 - down / 100);
  const monthly = monthlyPayment(loan, interestRate, years);

  return (
    <div className="grid gap-6 rounded-xl border bg-card p-6 @3xl:grid-cols-2">
      <div className="flex flex-col gap-4">
        <label htmlFor={`${id}-price`} className="flex flex-col gap-1.5 text-sm font-medium">
          Vehicle price
          <input id={`${id}-price`} type="number" min={0} step={50_000} value={price}
            onChange={(event) => setPrice(Math.max(0, Number(event.target.value)))}
            className="h-10 rounded-md border bg-background px-3 text-base font-normal" />
        </label>
        <label htmlFor={`${id}-down`} className="flex flex-col gap-1.5 text-sm font-medium">
          Down payment: {down}%
          <input id={`${id}-down`} type="range" min={0} max={90} step={5} value={down}
            onChange={(event) => setDown(Number(event.target.value))} className="accent-primary" />
        </label>
        <label htmlFor={`${id}-years`} className="flex flex-col gap-1.5 text-sm font-medium">
          Years: {years}
          <input id={`${id}-years`} type="range" min={1} max={maxYears} step={1} value={years}
            onChange={(event) => setYears(Number(event.target.value))} className="accent-primary" />
        </label>
      </div>
      <div className="flex flex-col justify-center gap-1 rounded-lg bg-primary p-6 text-primary-foreground" aria-live="polite">
        <p className="text-sm opacity-90">Estimated monthly payment</p>
        <p className="text-3xl font-bold">{formatPrice(Math.round(monthly), currency)}</p>
        <p className="text-sm opacity-90">
          Loan {formatPrice(Math.round(loan), currency)} at {interestRate}% a year over {years} {years === 1 ? "year" : "years"}
        </p>
      </div>
    </div>
  );
}
