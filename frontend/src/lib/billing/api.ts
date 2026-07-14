import { api } from "@/lib/api/client";
import { query } from "@/lib/api/query";
import type { Checkout, Entitlements, Payment, PriceList, PricingRule, SlotPack } from "./types";

export const billingApi = {
  prices: (country: string) => api<PriceList>(`/api/v1/pricing${query({ country })}`, { auth: false }),
  entitlements: (country: string) => api<Entitlements>(`/api/v1/entitlements${query({ country })}`),
  /**
   * Starts a purchase. The idempotency key is generated once per purchase attempt: sending it
   * again (a retry, a double click) returns the same payment instead of starting another.
   */
  checkout: (idempotencyKey: string, categoryId: number, pack: SlotPack, country: string) =>
    api<{ payment: Payment; checkout: Checkout | null }>("/api/v1/payments", {
      method: "POST",
      headers: { "Idempotency-Key": idempotencyKey },
      body: { categoryId, pack, country },
    }),
  payments: () => api<Payment[]>("/api/v1/payments"),
  payment: (id: string) => api<Payment>(`/api/v1/payments/${id}`),
  /** Only with the mock gateway (local development). */
  testResult: (id: string, succeed: boolean) =>
    api<Payment>(`/api/v1/payments/${id}/test-result`, { method: "POST", body: { succeed } }),
  rules: () => api<PricingRule[]>("/api/v1/pricing/rules"),
  setRule: (rule: Omit<PricingRule, "id">) => api<PricingRule>("/api/v1/pricing/rules", { method: "PUT", body: rule }),
};

/** Sends the browser to the gateway's checkout by submitting its form (PayHere expects a POST). */
export function goToCheckout(checkout: Checkout) {
  const form = document.createElement("form");
  form.method = checkout.method;
  form.action = checkout.actionUrl;
  for (const [name, value] of Object.entries(checkout.fields)) {
    const input = document.createElement("input");
    input.type = "hidden";
    input.name = name;
    input.value = value;
    form.appendChild(input);
  }
  document.body.appendChild(form);
  form.submit();
}
