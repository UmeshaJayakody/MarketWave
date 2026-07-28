"use client";

import { useQueryClient } from "@tanstack/react-query";
import { CalendarCheckIcon } from "lucide-react";
import Link from "next/link";
import { useState, type FormEvent } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { FormField } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage } from "@/lib/api/problem";
import type { OwnerAd } from "@/lib/listings/types";
import { preordersApi } from "@/lib/preorders/api";
import { preorderKeys, usePreorderSetting } from "@/lib/preorders/hooks";
import type { PreorderSetting } from "@/lib/preorders/types";

function SettingForm({ ad, setting, onSaved }: { ad: OwnerAd; setting: PreorderSetting; onSaved: () => void }) {
  const queryClient = useQueryClient();
  const [enabled, setEnabled] = useState(setting.enabled);
  const [note, setNote] = useState(setting.note ?? "");
  const [busy, setBusy] = useState(false);

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setBusy(true);
    try {
      const saved = await preordersApi.changeSetting(ad.id, enabled, note.trim());
      queryClient.setQueryData(preorderKeys.setting(ad.id), saved);
      toast.success(saved.enabled ? "Buyers can now reserve this vehicle" : "Reservations turned off");
      onSaved();
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };

  return (
    <form onSubmit={submit} className="flex flex-col gap-4">
      <label className="flex items-center gap-3 text-sm font-medium">
        <input type="checkbox" role="switch" checked={enabled} onChange={(event) => setEnabled(event.target.checked)}
          className="size-4 accent-[var(--primary)]" />
        Take reservations for this vehicle
      </label>
      <FormField id={`reservation-note-${ad.id}`} label="Note for buyers (optional)" hint="Shown on the ad, e.g. when it arrives">
        <Input id={`reservation-note-${ad.id}`} maxLength={200} placeholder="Arriving next month" value={note}
          onChange={(event) => setNote(event.target.value)} />
      </FormField>
      <Button type="submit" disabled={busy}>{busy ? "Saving..." : "Save"}</Button>
    </form>
  );
}

/** Lets the seller turn reservations on or off for one live ad. */
export function ReservationSettingsDialog({ ad }: { ad: OwnerAd }) {
  const [open, setOpen] = useState(false);
  const setting = usePreorderSetting(ad.id, open);

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild>
        <Button variant="outline" size="sm"><CalendarCheckIcon /> Reservations</Button>
      </DialogTrigger>
      <DialogContent>
        <DialogTitle>Reservations</DialogTitle>
        <DialogDescription>
          Let buyers reserve this vehicle, for example while it is on its way. They leave a phone number and you call them
          back. <Link href="/seller/preorders" className="text-primary hover:underline">See your reservations</Link>
        </DialogDescription>
        {setting.data ? (
          <SettingForm ad={ad} setting={setting.data} onSaved={() => setOpen(false)} />
        ) : (
          <Skeleton className="h-32" />
        )}
      </DialogContent>
    </Dialog>
  );
}
