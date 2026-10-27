"use client";

import { useQueryClient } from "@tanstack/react-query";
import { PencilIcon, PlusIcon, TagIcon, Trash2Icon } from "lucide-react";
import { useId, useState, type FormEvent } from "react";
import { toast } from "sonner";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Dialog, DialogContent, DialogDescription, DialogTitle } from "@/components/ui/dialog";
import { EmptyState } from "@/components/ui/empty-state";
import { FormField } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { QueryState } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage } from "@/lib/api/problem";
import { refreshFinder } from "@/lib/stations/actions";
import { stationsApi } from "@/lib/stations/api";
import { colomboDate, formatDay } from "@/lib/stations/format";
import { stationKeys, useStationOffers } from "@/lib/stations/hooks";
import type { Offer, OfferInput } from "@/lib/stations/types";
import { PhotoField } from "./photo-field";

/** The owner's offers: each shows on the station's page between its dates, and marks the station in the finder. */
export function StationOffers({ stationId }: { stationId: string }) {
  const query = useStationOffers(stationId);
  const queryClient = useQueryClient();
  const [editing, setEditing] = useState<Offer | "new" | null>(null);

  const changed = async () => {
    await queryClient.invalidateQueries({ queryKey: stationKeys.offers(stationId) });
    await refreshFinder();
  };

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <p className="text-sm text-muted-foreground">Up to 10 running at once. Expired offers stay here to reuse.</p>
        <Button onClick={() => setEditing("new")}><PlusIcon /> New offer</Button>
      </div>
      <QueryState query={query} loading={<Skeleton className="h-32" />} isEmpty={(list) => list.length === 0}
        empty={<EmptyState icon={<TagIcon />} title="No offers yet">A discount or a package brings people in, and the finder can show only stations with offers.</EmptyState>}>
        {(list) => (
          <ul aria-label="Offers" className="flex flex-col gap-3">
            {list.map((offer) => (
              <li key={offer.id} className="flex flex-wrap items-start justify-between gap-3 border bg-card p-4">
                <div className="flex min-w-0 flex-col gap-1">
                  <p className="flex flex-wrap items-center gap-2 font-semibold">
                    {offer.title}
                    {offer.active ? <Badge variant="success">Running</Badge> : <Badge variant="secondary">Not running</Badge>}
                  </p>
                  {offer.priceLabel && <p className="font-medium tabular-nums">{offer.priceLabel}</p>}
                  {offer.description && <p className="text-sm text-muted-foreground">{offer.description}</p>}
                  <p className="text-xs text-muted-foreground">{formatDay(offer.startsOn)} to {formatDay(offer.endsOn)}</p>
                </div>
                <div className="flex gap-1">
                  <Button variant="ghost" size="sm" onClick={() => setEditing(offer)}><PencilIcon /> Edit</Button>
                  <ConfirmDialog trigger={<Button variant="ghost" size="sm" aria-label={`Delete ${offer.title}`}><Trash2Icon /></Button>}
                    title="Delete this offer?" description="It comes off the station's page." confirmLabel="Delete" destructive
                    onConfirm={async () => {
                      try {
                        await stationsApi.deleteOffer(stationId, offer.id);
                        await changed();
                        toast.success("Offer deleted");
                      } catch (error) {
                        toast.error(errorMessage(error));
                      }
                    }} />
                </div>
              </li>
            ))}
          </ul>
        )}
      </QueryState>
      <Dialog open={editing != null} onOpenChange={(open) => !open && setEditing(null)}>
        <DialogContent className="max-w-lg">
          <DialogTitle>{editing === "new" ? "New offer" : "Edit the offer"}</DialogTitle>
          <DialogDescription>It shows on the station&apos;s page from the first day to the last.</DialogDescription>
          {editing && (
            <OfferForm stationId={stationId} offer={editing === "new" ? null : editing}
              onSaved={async () => {
                await changed();
                setEditing(null);
              }} />
          )}
        </DialogContent>
      </Dialog>
    </div>
  );
}

function OfferForm({ stationId, offer, onSaved }: { stationId: string; offer: Offer | null; onSaved: () => Promise<void> }) {
  const id = useId();
  // Made when the dialog opens: today, and a month on, in Sri Lanka.
  const [defaults] = useState(() => {
    const now = new Date();
    return { startsOn: colomboDate(now), endsOn: colomboDate(now, 30) };
  });
  const [image, setImage] = useState<string[]>(offer?.imageUrl ? [offer.imageUrl] : []);
  const [busy, setBusy] = useState(false);

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const text = (name: string) => String(data.get(name) ?? "").trim();
    const input: OfferInput = {
      title: text("title"), description: text("description") || undefined, priceLabel: text("priceLabel") || undefined,
      imageUrl: image[0] ?? null, startsOn: text("startsOn"), endsOn: text("endsOn"),
    };
    setBusy(true);
    try {
      if (offer) await stationsApi.updateOffer(stationId, offer.id, input);
      else await stationsApi.createOffer(stationId, input);
      await onSaved();
      toast.success(offer ? "Offer saved" : "Offer added");
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };

  return (
    <form onSubmit={submit} className="flex flex-col gap-4">
      <FormField id={`${id}-title`} label="Title">
        <Input id={`${id}-title`} name="title" required minLength={2} maxLength={80} defaultValue={offer?.title} placeholder="Full service at 20% off" />
      </FormField>
      <FormField id={`${id}-price`} label="Price (optional)" hint="As it should read: Rs 9,900, or 2 for 1.">
        <Input id={`${id}-price`} name="priceLabel" maxLength={40} defaultValue={offer?.priceLabel ?? ""} />
      </FormField>
      <FormField id={`${id}-description`} label="Details (optional)">
        <Textarea id={`${id}-description`} name="description" maxLength={500} rows={3} defaultValue={offer?.description ?? ""} />
      </FormField>
      <div className="grid grid-cols-2 gap-3">
        <FormField id={`${id}-starts`} label="From">
          <Input id={`${id}-starts`} name="startsOn" type="date" required defaultValue={offer?.startsOn ?? defaults.startsOn} />
        </FormField>
        <FormField id={`${id}-ends`} label="Until">
          <Input id={`${id}-ends`} name="endsOn" type="date" required defaultValue={offer?.endsOn ?? defaults.endsOn} />
        </FormField>
      </div>
      <PhotoField label="Photo (optional)" urls={image} onChange={setImage} max={1} aspect="aspect-square" />
      <div className="flex justify-end">
        <Button type="submit" pending={busy}>{offer ? "Save offer" : "Add offer"}</Button>
      </div>
    </form>
  );
}
