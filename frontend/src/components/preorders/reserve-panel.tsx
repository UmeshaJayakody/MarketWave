"use client";

import { useQueryClient } from "@tanstack/react-query";
import { CalendarCheckIcon } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { toast } from "sonner";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { FormField } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage, isApiError } from "@/lib/api/problem";
import { loginUrl } from "@/lib/auth/redirect";
import { useAuthStore } from "@/lib/auth/store";
import { preordersApi } from "@/lib/preorders/api";
import { preorderKeys, useMyPreorders, usePreorderSetting } from "@/lib/preorders/hooks";
import { isOpen, PREORDER_STATUS } from "@/lib/preorders/status";
import { uuid } from "@/lib/uuid";

function ReserveDialog({ adId, currency, phone }: { adId: string; currency: string; phone: string }) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const [open, setOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const [form, setForm] = useState({ phone, message: "", offer: "" });
  // One key per reservation the buyer means to send: a retry or double click cannot send two.
  const [idempotencyKey, setIdempotencyKey] = useState(uuid);
  const change = (patch: Partial<typeof form>) => {
    setForm({ ...form, ...patch });
    setIdempotencyKey(uuid());
  };

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setBusy(true);
    try {
      const preorder = await preordersApi.create(idempotencyKey, {
        adId,
        phone: form.phone.trim(),
        message: form.message.trim() || undefined,
        offerAmount: form.offer ? Number(form.offer) : undefined,
      });
      void queryClient.invalidateQueries({ queryKey: preorderKeys.all });
      toast.success("Reservation sent. The seller will be in touch.");
      router.push(`/preorders/${preorder.id}`);
    } catch (error) {
      const existing = isApiError(error) && error.code === "PREORDER_EXISTS" ? error.problem.preorderId : null;
      if (typeof existing === "string") {
        router.push(`/preorders/${existing}`);
        return;
      }
      toast.error(errorMessage(error));
      setBusy(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild>
        <Button><CalendarCheckIcon /> Reserve this vehicle</Button>
      </DialogTrigger>
      <DialogContent>
        <DialogTitle>Reserve this vehicle</DialogTitle>
        <DialogDescription>
          The seller calls you back to agree the details. Reserving is free and you can cancel any time.
        </DialogDescription>
        <form onSubmit={submit} className="flex flex-col gap-4">
          <FormField id="reserve-phone" label="Your phone number">
            <Input id="reserve-phone" type="tel" autoComplete="tel" required minLength={7} maxLength={30}
              value={form.phone} onChange={(event) => change({ phone: event.target.value })} />
          </FormField>
          <FormField id="reserve-offer" label={`Your offer (${currency}, optional)`}>
            <Input id="reserve-offer" type="number" inputMode="numeric" min={1} value={form.offer}
              onChange={(event) => change({ offer: event.target.value })} />
          </FormField>
          <FormField id="reserve-message" label="Message (optional)">
            <Textarea id="reserve-message" rows={3} maxLength={1000} placeholder="When can I see it?"
              value={form.message} onChange={(event) => change({ message: event.target.value })} />
          </FormField>
          <Button type="submit" disabled={busy}>{busy ? "Sending..." : "Send reservation"}</Button>
        </form>
      </DialogContent>
    </Dialog>
  );
}

/** Shown on an ad whose seller takes reservations: what they say, and a way to reserve. */
export function ReservePanel({ adId, ownerId, adPath, currency }: { adId: string; ownerId: string; adPath: string; currency: string }) {
  const status = useAuthStore((state) => state.status);
  const user = useAuthStore((state) => state.user);
  const setting = usePreorderSetting(adId);
  const signedIn = status === "authenticated";
  const mine = user?.id === ownerId;
  const reservations = useMyPreorders(signedIn && !mine && setting.data?.enabled === true);

  if (!setting.data?.enabled) return null;
  const existing = reservations.data?.find((preorder) => preorder.adId === adId && isOpen(preorder.status));

  return (
    <Card role="region" aria-label="Reservations" className="gap-3">
      <span className="flex items-center gap-2 font-semibold">
        <CalendarCheckIcon className="size-5 text-primary" /> Taking reservations
      </span>
      {setting.data.note && <p className="text-sm">{setting.data.note}</p>}
      {mine ? (
        <p className="text-sm text-muted-foreground">
          Buyers can reserve this vehicle. <Link href="/seller/preorders" className="text-primary hover:underline">See reservations</Link>
        </p>
      ) : status === "loading" || (signedIn && reservations.isPending) ? (
        <Skeleton className="h-10 w-full" />
      ) : !signedIn ? (
        <Button asChild variant="outline"><Link href={loginUrl(adPath)}><CalendarCheckIcon /> Sign in to reserve</Link></Button>
      ) : existing ? (
        <div className="flex flex-col gap-2">
          <p className="flex items-center gap-2 text-sm">
            You&apos;ve reserved this vehicle <Badge variant={PREORDER_STATUS[existing.status].variant}>{PREORDER_STATUS[existing.status].label}</Badge>
          </p>
          <Button asChild variant="outline"><Link href={`/preorders/${existing.id}`}>View your reservation</Link></Button>
        </div>
      ) : !user?.emailVerified ? (
        <p className="text-sm text-muted-foreground">
          <Link href="/account" className="text-primary hover:underline">Confirm your email address</Link> to reserve vehicles.
        </p>
      ) : (
        <ReserveDialog adId={adId} currency={currency} phone={user.phone ?? ""} />
      )}
    </Card>
  );
}
