"use client";

import { useQueryClient } from "@tanstack/react-query";
import { CalendarClockIcon, ShipIcon } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { toast } from "sonner";
import { SiteSignInDialog } from "@/components/sites/site-account";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { describedBy, FormField } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage, isApiError } from "@/lib/api/problem";
import { loginUrl } from "@/lib/auth/redirect";
import { useAuthStore } from "@/lib/auth/store";
import type { Availability } from "@/lib/listings/types";
import { preordersApi } from "@/lib/preorders/api";
import { arrivalLabel, originName } from "@/lib/preorders/format";
import { preorderKeys, useMyPreorders, usePreorderAd } from "@/lib/preorders/hooks";
import { isActive } from "@/lib/preorders/status";
import { uuid } from "@/lib/uuid";
import { PlacesBar } from "./parts";

/** Where the panel is: MarketWave, or a dealer's own site, where links lead back to MarketWave. */
type DealerSite = { marketplaceUrl: string; storeName: string };

function RegisterDialog({ adId, phone, site }: { adId: string; phone: string; site?: DealerSite }) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const [open, setOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const [form, setForm] = useState({ phone, message: "" });
  const [phoneError, setPhoneError] = useState<string>();
  // One key per registration the buyer means to send: a retry or double click can't take two places.
  const [idempotencyKey, setIdempotencyKey] = useState(uuid);
  const change = (patch: Partial<typeof form>) => {
    setForm({ ...form, ...patch });
    setIdempotencyKey(uuid());
    setPhoneError(undefined);
  };

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (form.phone.replace(/\D/g, "").length < 7) {
      setPhoneError("Enter a phone number the dealer can call.");
      document.getElementById("register-phone")?.focus();
      return;
    }
    setBusy(true);
    try {
      const registration = await preordersApi.register(idempotencyKey, {
        adId, phone: form.phone.trim(), message: form.message.trim() || undefined,
      });
      void queryClient.invalidateQueries({ queryKey: preorderKeys.all });
      if (site) {
        // A dealer's site has no account pages: the buyer stays here, and follows it on MarketWave.
        toast.success("You're registered. Follow it from your MarketWave account.");
        setOpen(false);
        setBusy(false);
        return;
      }
      toast.success("You're registered. The dealer will keep you posted.");
      router.push(`/preorders/${registration.id}`);
    } catch (error) {
      const existing = isApiError(error) && error.code === "PREORDER_EXISTS" ? error.problem.preorderId : null;
      if (typeof existing === "string") {
        if (site) {
          void queryClient.invalidateQueries({ queryKey: preorderKeys.all });
          setOpen(false);
          setBusy(false);
          return;
        }
        router.push(`/preorders/${existing}`);
        return;
      }
      if (isApiError(error) && error.code === "INVALID_PHONE") {
        setPhoneError(error.message);
      } else {
        toast.error(errorMessage(error));
        void queryClient.invalidateQueries({ queryKey: preorderKeys.ad(adId) });
      }
      setBusy(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild>
        <Button><CalendarClockIcon /> Pre-order this vehicle</Button>
      </DialogTrigger>
      <DialogContent>
        <DialogTitle>Pre-order this vehicle</DialogTitle>
        <DialogDescription>
          You take one of the places. The dealer calls you to agree the details, and you follow the shipment from your
          account. Registering is free; any deposit is paid to the dealer directly.
        </DialogDescription>
        <form method="post" onSubmit={submit} noValidate className="flex flex-col gap-4">
          <FormField id="register-phone" label="Your phone number" error={phoneError}>
            <Input {...describedBy("register-phone", phoneError)} type="tel" autoComplete="tel" maxLength={30}
              value={form.phone} onChange={(event) => change({ phone: event.target.value })} />
          </FormField>
          <FormField id="register-message" label="Message for the dealer (optional)">
            <Textarea id="register-message" rows={3} maxLength={1000} placeholder="Colour, trim, when you can pay a deposit..."
              value={form.message} onChange={(event) => change({ message: event.target.value })} />
          </FormField>
          <Button type="submit" pending={busy}>Register</Button>
        </form>
      </DialogContent>
    </Dialog>
  );
}

/**
 * On a pre-order ad: when it arrives and from where, how full it is, and a way to register.
 * On a dealer's own site (`site`), signing in happens in a dialog and the buyer's and dealer's
 * pages are on MarketWave.
 */
export function PreorderPanel({ adId, ownerId, adPath, availability, site }: {
  adId: string;
  ownerId: string;
  adPath: string;
  availability: Availability;
  site?: DealerSite;
}) {
  const status = useAuthStore((state) => state.status);
  const user = useAuthStore((state) => state.user);
  const ad = usePreorderAd(adId);
  const signedIn = status === "authenticated";
  const mine = user?.id === ownerId;
  const registrations = useMyPreorders(signedIn && !mine);
  // Signing out on a dealer's site leaves the page (and the last list) in place.
  const existing = signedIn
    ? registrations.data?.find((registration) => registration.adId === adId && isActive(registration.status))
    : undefined;
  const arrival = arrivalLabel(availability.expectedArrival);
  const onMarketWave = (path: string) => (site ? `${site.marketplaceUrl}${path}` : path);
  const origin = originName(availability.originCountry);

  return (
    <Card role="region" aria-label="Pre-order" className="gap-4">
      <div className="flex flex-col gap-1">
        <span className="flex items-center gap-2 font-semibold">
          <ShipIcon className="size-5 text-primary-text" /> On its way: pre-order
        </span>
        <p className="text-sm text-muted-foreground">
          {[arrival && `Arriving ${arrival}`, origin && `from ${origin}`].filter(Boolean).join(" ")}
          {arrival || origin ? "." : ""}
        </p>
      </div>
      {ad.data ? (
        <>
          <PlacesBar registered={ad.data.registered} places={ad.data.places} open={ad.data.open} />
          {ad.data.note && <p className="text-sm">{ad.data.note}</p>}
        </>
      ) : (
        <Skeleton className="h-9 w-full" />
      )}
      {mine ? (
        <Button asChild variant="outline"><Link href={onMarketWave(`/seller/preorders/${adId}`)}>Manage pre-orders</Link></Button>
      ) : status === "loading" || !ad.data || (signedIn && registrations.isPending) ? (
        <Skeleton className="h-11 w-full" />
      ) : existing ? (
        <div className="flex flex-col gap-2">
          <p className="text-sm">You&apos;re registered. Now: <span className="font-medium">{existing.stageLabel}</span></p>
          <Button asChild variant="outline">
            <Link href={onMarketWave(`/preorders/${existing.id}`)}>Follow your pre-order{site && " on MarketWave"}</Link>
          </Button>
        </div>
      ) : !ad.data.takesRegistrations ? (
        <p className="text-sm text-muted-foreground">
          {ad.data.registered >= ad.data.places ? "All places are taken." : "The dealer isn't taking more registrations."}
          {" "}You can still message the dealer from this page.
        </p>
      ) : !signedIn ? (
        site ? (
          <SiteSignInDialog marketplaceUrl={site.marketplaceUrl} storeName={site.storeName}
            trigger={<Button variant="outline"><CalendarClockIcon /> Sign in to pre-order</Button>} />
        ) : (
          <Button asChild variant="outline"><Link href={loginUrl(adPath)}><CalendarClockIcon /> Sign in to pre-order</Link></Button>
        )
      ) : !user?.emailVerified ? (
        <p className="text-sm text-muted-foreground">
          <Link href={onMarketWave("/account")} className="text-primary-text hover:underline">Confirm your email address</Link> to pre-order vehicles.
        </p>
      ) : (
        <RegisterDialog adId={adId} phone={user.phone ?? ""} site={site} />
      )}
    </Card>
  );
}
