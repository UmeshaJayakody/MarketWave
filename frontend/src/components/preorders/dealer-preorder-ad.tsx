"use client";

import { useQueryClient } from "@tanstack/react-query";
import { ArrowDownIcon, ArrowUpIcon, CalendarClockIcon, MegaphoneIcon, PlusIcon, Trash2Icon } from "lucide-react";
import Link from "next/link";
import { useParams } from "next/navigation";
import { useState, type FormEvent } from "react";
import { toast } from "sonner";
import { WebsiteTag } from "@/components/sites/website-tag";
import { BackLink } from "@/components/ui/back-link";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { EmptyState } from "@/components/ui/empty-state";
import { describedBy, FormField } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import { OptionCard } from "@/components/ui/option-card";
import { QueryError, QueryState } from "@/components/ui/query-state";
import { RelativeTime } from "@/components/ui/relative-time";
import { Skeleton } from "@/components/ui/skeleton";
import { StatTile } from "@/components/ui/stat-tile";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage, isApiError } from "@/lib/api/problem";
import { formatPrice } from "@/lib/listings/format";
import { preordersApi } from "@/lib/preorders/api";
import { arrivalLabel } from "@/lib/preorders/format";
import { preorderKeys, useDealerPreorderAds, usePreorderAd, usePreorderRegistrations } from "@/lib/preorders/hooks";
import { holdsPlace, PREORDER_STATUS } from "@/lib/preorders/status";
import type { PreorderAd, Registration, Stage } from "@/lib/preorders/types";

/** One message to several people at once: everyone waiting, or the people chosen. */
function MessageDialog({ adId, recipients, trigger }: { adId: string; recipients: Registration[] | null; trigger: string }) {
  const queryClient = useQueryClient();
  const [open, setOpen] = useState(false);
  const [body, setBody] = useState("");
  const [busy, setBusy] = useState(false);

  const send = async (event: FormEvent) => {
    event.preventDefault();
    if (!body.trim()) return;
    setBusy(true);
    try {
      const { count } = await preordersApi.broadcast(adId, body.trim(), recipients?.map((registration) => registration.id));
      void queryClient.invalidateQueries({ queryKey: preorderKeys.all });
      toast.success(`Sent to ${count} ${count === 1 ? "person" : "people"}`);
      setBody("");
      setOpen(false);
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild>
        <Button variant="outline" size="sm"><MegaphoneIcon /> {trigger}</Button>
      </DialogTrigger>
      <DialogContent>
        <DialogTitle>{recipients ? `Message ${recipients.length} ${recipients.length === 1 ? "person" : "people"}` : "Message everyone waiting"}</DialogTitle>
        <DialogDescription>
          Each person gets it in their pre-order&apos;s messages, with a notification and an email.
        </DialogDescription>
        <form method="post" onSubmit={send} className="flex flex-col gap-4">
          <FormField id="broadcast-body" label="Message">
            <Textarea id="broadcast-body" rows={4} maxLength={2000} value={body} placeholder="The ship is two days early..."
              onChange={(event) => setBody(event.target.value)} />
          </FormField>
          <Button type="submit" pending={busy} disabled={!body.trim()}>Send</Button>
        </form>
      </DialogContent>
    </Dialog>
  );
}

/** Moves the chosen people to a stage, with a note each of them sees. */
function MoveSelected({ adId, stages, selected, onDone }: {
  adId: string;
  stages: Stage[];
  selected: Registration[];
  onDone: () => void;
}) {
  const queryClient = useQueryClient();
  const [stageKey, setStageKey] = useState(stages[1]?.key ?? stages[0]?.key ?? "");
  const [note, setNote] = useState("");
  const [busy, setBusy] = useState(false);

  const move = async (event: FormEvent) => {
    event.preventDefault();
    setBusy(true);
    try {
      const { count } = await preordersApi.moveToStage(adId, selected.map((registration) => registration.id), stageKey,
        note.trim() || undefined);
      await queryClient.invalidateQueries({ queryKey: preorderKeys.all });
      toast.success(count === 0 ? "They were already at that stage" : `Moved ${count} ${count === 1 ? "person" : "people"}; each is told`);
      setNote("");
      onDone();
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };

  return (
    <form method="post" onSubmit={move} className="grid gap-3 border bg-subtle p-3 sm:grid-cols-[1fr_1.4fr_auto] sm:items-end">
      <FormField id="bulk-stage" label={`Move ${selected.length} to`}>
        <NativeSelect id="bulk-stage" value={stageKey} onChange={(event) => setStageKey(event.target.value)}>
          {stages.map((stage) => <option key={stage.key} value={stage.key}>{stage.label}</option>)}
        </NativeSelect>
      </FormField>
      <FormField id="bulk-note" label="Note (optional)">
        <Input id="bulk-note" maxLength={500} placeholder="Unloading at Colombo on Thursday" value={note}
          onChange={(event) => setNote(event.target.value)} />
      </FormField>
      <Button type="submit" pending={busy}>Move</Button>
    </form>
  );
}

function People({ adId, stages }: { adId: string; stages: Stage[] }) {
  const query = usePreorderRegistrations(adId);
  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [showClosed, setShowClosed] = useState(false);

  return (
    <QueryState query={query} loading={<Skeleton className="h-48" />}
      isEmpty={(list) => list.length === 0}
      empty={
        <EmptyState icon={<CalendarClockIcon />} title="Nobody has registered yet">
          Buyers register from the ad. You&apos;ll be told each time someone does.
        </EmptyState>
      }>
      {(list) => {
        const visible = list.filter((registration) => showClosed || holdsPlace(registration.status));
        const chosen = visible.filter((registration) => selected.has(registration.id));
        const allChosen = visible.length > 0 && chosen.length === visible.length;
        const toggle = (id: string) => setSelected((current) => {
          const next = new Set(current);
          if (next.has(id)) next.delete(id); else next.add(id);
          return next;
        });
        return (
          <div className="flex flex-col gap-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <label className="flex items-center gap-2 text-sm">
                <input type="checkbox" checked={allChosen} className="size-4 accent-[var(--primary)]"
                  onChange={() => setSelected(allChosen ? new Set() : new Set(visible.map((registration) => registration.id)))} />
                Select all {visible.length}
              </label>
              <div className="flex flex-wrap items-center gap-2">
                <label className="flex items-center gap-2 text-sm text-muted-foreground">
                  <input type="checkbox" checked={showClosed} className="size-4 accent-[var(--primary)]"
                    onChange={(event) => setShowClosed(event.target.checked)} />
                  Show cancelled and removed
                </label>
                {chosen.length > 0
                  ? <MessageDialog adId={adId} recipients={chosen} trigger={`Message ${chosen.length}`} />
                  : <MessageDialog adId={adId} recipients={null} trigger="Message everyone waiting" />}
              </div>
            </div>
            {chosen.length > 0 && (
              <MoveSelected adId={adId} stages={stages} selected={chosen} onDone={() => setSelected(new Set())} />
            )}
            <ul aria-label="People registered" className="flex flex-col divide-y border-y">
              {visible.map((registration) => {
                const status = PREORDER_STATUS[registration.status];
                return (
                  <li key={registration.id} className="grid grid-cols-[auto_1fr] gap-x-3 gap-y-1 py-3 sm:grid-cols-[auto_1.2fr_1fr_auto] sm:items-center">
                    <input type="checkbox" aria-label={`Select ${registration.buyerName}`} checked={selected.has(registration.id)}
                      onChange={() => toggle(registration.id)} className="mt-1 size-4 accent-[var(--primary)] sm:mt-0" />
                    <div className="min-w-0">
                      <Link href={`/preorders/${registration.id}`} className="font-semibold hover:text-primary-text">{registration.buyerName}</Link>
                      {registration.fromWebsite && <WebsiteTag />}
                      <p className="truncate text-sm text-muted-foreground">
                        <a href={`tel:${registration.phone.replace(/[^\d+]/g, "")}`} className="hover:text-foreground">{registration.phone}</a>
                        {registration.email && <> · <a href={`mailto:${registration.email}`} className="hover:text-foreground">{registration.email}</a></>}
                      </p>
                      {registration.message && <p className="line-clamp-1 text-sm">&ldquo;{registration.message}&rdquo;</p>}
                    </div>
                    <div className="col-start-2 flex flex-col gap-0.5 text-sm sm:col-start-auto">
                      <span><span className="text-muted-foreground">Stage: </span><span className="font-medium">{registration.stageLabel}</span></span>
                      <span className="text-muted-foreground">
                        {registration.deposit
                          ? <>Deposit {formatPrice(registration.deposit.amount, registration.deposit.currency ?? "LKR")}</>
                          : "No deposit recorded"}
                        {" · "}<RelativeTime iso={registration.createdAt} prefix="registered " />
                      </span>
                    </div>
                    <div className="col-start-2 sm:col-start-auto"><Badge variant={status.variant}>{status.label}</Badge></div>
                  </li>
                );
              })}
            </ul>
          </div>
        );
      }}
    </QueryState>
  );
}

/** Places, the switch, a note and the stages, as the dealer edits them. */
function SettingsForm({ adId, ad }: { adId: string; ad: PreorderAd }) {
  const queryClient = useQueryClient();
  const [places, setPlaces] = useState(String(ad.places));
  const [open, setOpen] = useState(ad.open);
  const [note, setNote] = useState(ad.note ?? "");
  const [stages, setStages] = useState<{ key?: string; label: string }[]>(ad.stages);
  const [errors, setErrors] = useState<{ places?: string; stages?: string }>({});
  const [busy, setBusy] = useState(false);

  const move = (index: number, by: number) => setStages((current) => {
    const next = [...current];
    const [stage] = next.splice(index, 1);
    next.splice(index + by, 0, stage);
    return next;
  });

  const save = async (event: FormEvent) => {
    event.preventDefault();
    const found: typeof errors = {};
    const count = Number(places);
    if (!Number.isInteger(count) || count < 1 || count > 500) found.places = "Use a number of places from 1 to 500.";
    else if (count < ad.registered) found.places = `${ad.registered} people are registered, so there must be at least ${ad.registered} places.`;
    if (stages.length < 2) found.stages = "Use at least two stages.";
    else if (stages.some((stage) => !stage.label.trim())) found.stages = "Give every stage a name.";
    setErrors(found);
    if (Object.keys(found).length > 0) return;
    setBusy(true);
    try {
      const saved = await preordersApi.changeSettings(adId, {
        places: count, open, note: note.trim() || undefined,
        stages: stages.map((stage) => ({ key: stage.key, label: stage.label.trim() })),
      });
      queryClient.setQueryData(preorderKeys.ad(adId), saved);
      setStages(saved.stages);
      void queryClient.invalidateQueries({ queryKey: preorderKeys.all });
      toast.success("Pre-order settings saved");
    } catch (error) {
      if (isApiError(error) && error.code === "STAGE_IN_USE") setErrors({ stages: error.message });
      else if (isApiError(error) && error.code === "PLACES_BELOW_REGISTERED") setErrors({ places: error.message });
      else toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };

  return (
    <form method="post" onSubmit={save} noValidate className="flex flex-col gap-5">
      <div className="grid gap-4 sm:grid-cols-2">
        <FormField id="settings-places" label="Places" error={errors.places}
          hint="How many buyers can register. Registration closes when they're all taken.">
          <Input {...describedBy("settings-places", errors.places)} type="number" inputMode="numeric" min={1} max={500}
            value={places} onChange={(event) => setPlaces(event.target.value)} />
        </FormField>
        <FormField id="settings-note" label="Note for buyers (optional)" hint="Shown on the ad, e.g. what the price includes">
          <Input id="settings-note" maxLength={200} value={note} onChange={(event) => setNote(event.target.value)} />
        </FormField>
      </div>
      <OptionCard type="checkbox" checked={open} onChange={(event) => setOpen(event.target.checked)}
        label="Take registrations" description="Turn off to stop new registrations before the places run out." />
      <fieldset className="flex flex-col gap-2" aria-describedby={errors.stages ? "settings-stages-error" : undefined}>
        <legend className="caps pb-1 text-muted-foreground">Stages</legend>
        <p className="text-sm text-muted-foreground">
          What each buyer goes through, first to last. Reaching the last stage completes their pre-order. A stage someone
          is at can&apos;t be removed.
        </p>
        <ol className="flex flex-col gap-2">
          {stages.map((stage, index) => (
            <li key={stage.key ?? `new-${index}`} className="flex items-center gap-1 sm:gap-2">
              <span className="w-5 shrink-0 text-right font-mono text-sm text-muted-foreground tabular-nums sm:w-6">{index + 1}</span>
              <Input aria-label={`Stage ${index + 1}`} maxLength={40} value={stage.label}
                onChange={(event) => setStages((current) => current.map((item, i) => (i === index ? { ...item, label: event.target.value } : item)))} />
              <Button variant="ghost" size="icon" className="size-8 shrink-0 sm:size-10" aria-label="Move up" disabled={index === 0} onClick={() => move(index, -1)}><ArrowUpIcon /></Button>
              <Button variant="ghost" size="icon" className="size-8 shrink-0 sm:size-10" aria-label="Move down" disabled={index === stages.length - 1} onClick={() => move(index, 1)}><ArrowDownIcon /></Button>
              <Button variant="ghost" size="icon" className="size-8 shrink-0 sm:size-10" aria-label={`Remove ${stage.label || "stage"}`} disabled={stages.length <= 2}
                onClick={() => setStages((current) => current.filter((_, i) => i !== index))}><Trash2Icon /></Button>
            </li>
          ))}
        </ol>
        {errors.stages && <p id="settings-stages-error" className="text-xs text-destructive">{errors.stages}</p>}
        <Button variant="outline" size="sm" className="self-start" disabled={stages.length >= 12}
          onClick={() => setStages((current) => [...current.slice(0, -1), { label: "" }, ...current.slice(-1)])}>
          <PlusIcon /> Add a stage
        </Button>
      </fieldset>
      <Button type="submit" pending={busy} className="self-start">Save settings</Button>
    </form>
  );
}

/** One of the dealer's pre-order vehicles: its numbers, everyone registered, and its settings. */
export function DealerPreorderAd() {
  const { adId } = useParams<{ adId: string }>();
  const ads = useDealerPreorderAds();
  const ad = usePreorderAd(adId);
  const summary = ads.data?.find((item) => item.adId === adId);

  if (ads.isError || ad.isError) {
    return <QueryError error={ads.error ?? ad.error} retry={() => { void ads.refetch(); void ad.refetch(); }} />;
  }
  if (!ads.data || !ad.data) return <Skeleton aria-busy className="h-96" />;
  if (!summary) {
    return (
      <EmptyState icon={<CalendarClockIcon />} title="This isn't one of your pre-orders"
        action={<Button asChild variant="outline"><Link href="/seller/preorders">All pre-orders</Link></Button>}>
        The vehicle may not be listed as a pre-order any more.
      </EmptyState>
    );
  }
  const arrival = arrivalLabel(summary.expectedArrival);

  return (
    <div className="flex flex-col gap-8">
      <div className="flex flex-col gap-2">
        <BackLink href="/seller/preorders">All pre-orders</BackLink>
        <div className="flex flex-wrap items-end justify-between gap-3">
          <div>
            <h2 className="heading">{summary.title}</h2>
            <p className="text-sm text-muted-foreground">{arrival ? `Arriving ${arrival}` : "Arrival not set"}</p>
          </div>
          <Button asChild variant="outline" size="sm"><Link href={`/ads/${summary.slug}`}>See the ad</Link></Button>
        </div>
      </div>
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
        <StatTile label="Registered" value={`${summary.registered}/${summary.places}`} hint={ad.data.takesRegistrations ? "Taking registrations" : "Registration closed"} />
        <StatTile label="Waiting" value={summary.registered - summary.completed} />
        <StatTile label="Handed over" value={summary.completed} />
        <StatTile label="Deposits" value={summary.deposits} />
      </div>
      <section aria-labelledby="people-heading" className="flex flex-col gap-3">
        <h3 id="people-heading" className="text-lg font-semibold tracking-tight">People</h3>
        <People adId={adId} stages={ad.data.stages} />
      </section>
      <Card>
        <CardHeader>
          <CardTitle>Settings</CardTitle>
          <CardDescription>Places, registration and the stages buyers follow.</CardDescription>
        </CardHeader>
        <SettingsForm key={ad.data.stages.map((stage) => stage.key).join()} adId={adId} ad={ad.data} />
      </Card>
    </div>
  );
}
