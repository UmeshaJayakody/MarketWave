"use client";

import { useQueryClient } from "@tanstack/react-query";
import { ArrowDownIcon, ArrowUpIcon, PlusIcon, Trash2Icon } from "lucide-react";
import { useRouter } from "next/navigation";
import { useId, useMemo, useState, type FormEvent, type ReactNode } from "react";
import { toast } from "sonner";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { FormField, describedBy } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import { OptionCard } from "@/components/ui/option-card";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage, isApiError } from "@/lib/api/problem";
import { refreshFinder } from "@/lib/stations/actions";
import { stationsApi } from "@/lib/stations/api";
import { CONNECTORS, CONNECTOR_LABELS, DAYS, DAY_LABELS, TYPES, TYPE_LABELS } from "@/lib/stations/format";
import { stationKeys } from "@/lib/stations/hooks";
import type { Connector, Day, OwnedStation, StationInput, StationType } from "@/lib/stations/types";
import { useUnsavedChangesGuard } from "@/lib/use-unsaved-changes-guard";
import { uuid } from "@/lib/uuid";
import { LocationPicker, type Point } from "./location-picker";
import { TYPE_ICONS } from "./parts";
import { PhotoField } from "./photo-field";

const TYPE_HINTS: Record<StationType, string> = {
  SERVICE: "Servicing, repairs, oil changes, tyres",
  WASH: "Washing, detailing, polishing",
  CHARGING: "EV chargers people can use",
};

interface ServiceRow { uid: string; key?: string; name: string; description: string; price: string; minutes: string }
interface ChargerRow { uid: string; connector: Connector; powerKw: string; howMany: string }
interface DayRow { open: boolean; opens: string; closes: string }

interface Draft {
  name: string;
  description: string;
  types: StationType[];
  phone: string;
  whatsapp: string;
  address: string;
  city: string;
  point: Point | null;
  logo: string[];
  cover: string[];
  photos: string[];
  services: ServiceRow[];
  chargers: ChargerRow[];
  hours: Record<Day, DayRow>;
  bookingsOpen: boolean;
  bays: string;
  slotMinutes: 30 | 60;
}

function draftOf(station?: OwnedStation): Draft {
  const hours = Object.fromEntries(DAYS.map((day) => {
    const entry = station?.hours.find((hour) => hour.day === day);
    // A new station starts open 8 to 6 on weekdays and Saturday.
    return [day, entry ? { open: true, opens: entry.opens, closes: entry.closes }
      : { open: !station && day !== "SUN", opens: "08:00", closes: "18:00" }];
  })) as Record<Day, DayRow>;
  return {
    name: station?.name ?? "", description: station?.description ?? "", types: station?.types ?? [],
    phone: station?.phone ?? "", whatsapp: station?.whatsapp ?? "", address: station?.address ?? "", city: station?.city ?? "",
    point: station ? { latitude: station.latitude, longitude: station.longitude } : null,
    logo: station?.logoUrl ? [station.logoUrl] : [], cover: station?.coverUrl ? [station.coverUrl] : [], photos: station?.photos ?? [],
    services: (station?.services ?? []).map((service) => ({
      uid: service.key, key: service.key, name: service.name, description: service.description ?? "",
      price: service.price == null ? "" : String(service.price), minutes: service.minutes == null ? "" : String(service.minutes),
    })),
    chargers: (station?.chargers ?? []).map((charger) => ({
      uid: uuid(), connector: charger.connector, powerKw: String(charger.powerKw), howMany: String(charger.howMany),
    })),
    hours, bookingsOpen: station?.bookingsOpen ?? true, bays: String(station?.bays ?? 1), slotMinutes: station?.slotMinutes === 30 ? 30 : 60,
  };
}

const PHONE = /^[+0-9 ()-]{7,30}$/;

/** Problems the owner can fix before sending, by field; station-service checks the same and more. */
function problemsOf(draft: Draft): Record<string, string> {
  const problems: Record<string, string> = {};
  if (draft.name.trim().length < 2) problems.name = "Enter the station's name";
  if (draft.types.length === 0) problems.types = "Choose at least one";
  if (!PHONE.test(draft.phone.trim())) problems.phone = "Enter a number customers can call";
  if (draft.whatsapp.trim() && !PHONE.test(draft.whatsapp.trim())) problems.whatsapp = "Enter a WhatsApp number, or leave it empty";
  if (draft.address.trim().length < 3) problems.address = "Enter the address";
  if (draft.city.trim().length < 2) problems.city = "Enter the town";
  if (!draft.point) problems.point = "Put the pin on the map";
  if (draft.types.includes("CHARGING") && draft.chargers.length === 0) problems.chargers = "List at least one charger";
  draft.services.forEach((service, index) => {
    if (!service.name.trim()) problems[`service-${index}`] = "Name the service, or remove the row";
  });
  draft.chargers.forEach((charger, index) => {
    const kw = Number(charger.powerKw);
    if (!(kw >= 1 && kw <= 400)) problems[`charger-${index}`] = "Power from 1 to 400 kW";
  });
  DAYS.forEach((day) => {
    const row = draft.hours[day];
    if (row.open && !(row.opens < row.closes)) problems[`hours-${day}`] = "Opens before it closes";
  });
  return problems;
}

function inputOf(draft: Draft): StationInput {
  return {
    name: draft.name.trim(), description: draft.description.trim() || undefined, types: draft.types,
    phone: draft.phone.trim(), whatsapp: draft.whatsapp.trim() || undefined, address: draft.address.trim(), city: draft.city.trim(),
    latitude: draft.point?.latitude ?? 0, longitude: draft.point?.longitude ?? 0,
    logoUrl: draft.logo[0] ?? null, coverUrl: draft.cover[0] ?? null, photos: draft.photos,
    services: draft.services.map((service) => ({
      key: service.key, name: service.name.trim(), description: service.description.trim() || undefined,
      price: service.price.trim() === "" ? null : Number(service.price), minutes: service.minutes.trim() === "" ? null : Number(service.minutes),
    })),
    chargers: draft.types.includes("CHARGING") ? draft.chargers.map((charger) => ({
      connector: charger.connector, powerKw: Number(charger.powerKw), howMany: Number(charger.howMany) || 1,
    })) : [],
    hours: DAYS.filter((day) => draft.hours[day].open).map((day) => ({ day, opens: draft.hours[day].opens, closes: draft.hours[day].closes })),
    bookingsOpen: draft.bookingsOpen, bays: Math.min(20, Math.max(1, Number(draft.bays) || 1)), slotMinutes: draft.slotMinutes,
  };
}

function Panel({ title, description, children }: { title: string; description?: string; children: ReactNode }) {
  return (
    <section className="flex flex-col gap-5 border bg-card p-5 sm:p-6">
      <div className="flex flex-col gap-1">
        <h2 className="text-lg font-bold tracking-tight">{title}</h2>
        {description && <p className="text-sm text-muted-foreground">{description}</p>}
      </div>
      {children}
    </section>
  );
}

/** Lists a new station (sent for approval) or edits one (live straight away once approved). */
export function StationForm({ station }: { station?: OwnedStation }) {
  const id = useId();
  const router = useRouter();
  const queryClient = useQueryClient();
  const initial = useMemo(() => draftOf(station), [station]);
  const [draft, setDraft] = useState(initial);
  const [showProblems, setShowProblems] = useState(false);
  const [serverProblems, setServerProblems] = useState<string[]>([]);
  const [saving, setSaving] = useState(false);
  const dirty = JSON.stringify(draft) !== JSON.stringify(initial);
  useUnsavedChangesGuard(dirty && !saving);

  const problems = problemsOf(draft);
  const error = (key: string) => (showProblems ? problems[key] : undefined);
  const set = <K extends keyof Draft>(key: K, value: Draft[K]) => setDraft((current) => ({ ...current, [key]: value }));
  const field = (key: string) => `${id}-${key}`;

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setServerProblems([]);
    if (Object.keys(problems).length > 0) {
      setShowProblems(true);
      toast.error("Some details need fixing. They're marked below.");
      return;
    }
    setSaving(true);
    try {
      const saved = station
        ? await stationsApi.update(station.id, { ...inputOf(draft), version: station.version })
        : await stationsApi.create(inputOf(draft));
      queryClient.setQueryData(stationKeys.manage(saved.id), saved);
      await queryClient.invalidateQueries({ queryKey: stationKeys.mine });
      await refreshFinder();
      if (station) {
        setDraft(draftOf(saved));
        toast.success(saved.status === "APPROVED" ? "Saved. The changes are live." : "Saved");
      } else {
        toast.success("Sent for approval", { description: "We'll let you know as soon as it's live, usually within a day." });
        router.push(`/account/stations/${saved.id}`);
      }
    } catch (failure) {
      if (isApiError(failure) && failure.status === 409) {
        toast.error("This station changed since you opened it. Reload the page to see the latest, then make your change again.");
      } else if (isApiError(failure) && Array.isArray(failure.problem.violations)) {
        setServerProblems(failure.problem.violations as string[]);
        toast.error(errorMessage(failure));
      } else {
        toast.error(errorMessage(failure));
      }
    } finally {
      setSaving(false);
    }
  };

  const updateService = (index: number, change: Partial<ServiceRow>) =>
    set("services", draft.services.map((row, i) => (i === index ? { ...row, ...change } : row)));
  const moveService = (index: number, by: number) => {
    const rows = [...draft.services];
    [rows[index], rows[index + by]] = [rows[index + by], rows[index]];
    set("services", rows);
  };
  const updateCharger = (index: number, change: Partial<ChargerRow>) =>
    set("chargers", draft.chargers.map((row, i) => (i === index ? { ...row, ...change } : row)));
  const updateDay = (day: Day, change: Partial<DayRow>) => set("hours", { ...draft.hours, [day]: { ...draft.hours[day], ...change } });
  const copyMonday = () => set("hours", Object.fromEntries(DAYS.map((day) =>
    [day, ["SAT", "SUN"].includes(day) ? draft.hours[day] : { ...draft.hours.MON }])) as Record<Day, DayRow>);

  return (
    <form onSubmit={submit} noValidate className="flex flex-col gap-6">
      {serverProblems.length > 0 && (
        <Alert variant="error">
          <p className="font-medium">Please fix these:</p>
          <ul className="mt-1 list-disc pl-5">{serverProblems.map((problem) => <li key={problem}>{problem}</li>)}</ul>
        </Alert>
      )}

      <Panel title="The station" description="What people see first in the finder.">
        <FormField id={field("name")} label="Name" error={error("name")}>
          <Input {...describedBy(field("name"), error("name"))} value={draft.name} maxLength={80}
            onChange={(event) => set("name", event.target.value)} placeholder="e.g. Hill Country Motors" />
        </FormField>
        <fieldset className="flex flex-col gap-2" aria-describedby={error("types") ? field("types-error") : undefined}>
          <legend className="mb-1 text-sm font-medium">What it does</legend>
          <div className="grid gap-2 sm:grid-cols-3">
            {TYPES.map((type) => {
              const Icon = TYPE_ICONS[type];
              return (
                <OptionCard key={type} type="checkbox" label={TYPE_LABELS[type]} description={TYPE_HINTS[type]} icon={<Icon />}
                  checked={draft.types.includes(type)}
                  onChange={(event) => set("types", event.target.checked ? [...draft.types, type] : draft.types.filter((t) => t !== type))} />
              );
            })}
          </div>
          {error("types") && <p id={field("types-error")} className="text-xs text-destructive">{error("types")}</p>}
        </fieldset>
        <FormField id={field("description")} label="About the station (optional)" hint="What you're good at, brands you know, facilities.">
          <Textarea {...describedBy(field("description"))} value={draft.description} maxLength={2000} rows={4}
            onChange={(event) => set("description", event.target.value)} />
        </FormField>
      </Panel>

      <Panel title="Contact and place" description="Customers call, message or get directions from the station's page.">
        <div className="grid gap-4 sm:grid-cols-2">
          <FormField id={field("phone")} label="Phone" error={error("phone")}>
            <Input {...describedBy(field("phone"), error("phone"))} type="tel" autoComplete="tel" value={draft.phone}
              onChange={(event) => set("phone", event.target.value)} placeholder="081 222 3333" />
          </FormField>
          <FormField id={field("whatsapp")} label="WhatsApp (optional)" error={error("whatsapp")}>
            <Input {...describedBy(field("whatsapp"), error("whatsapp"))} type="tel" value={draft.whatsapp}
              onChange={(event) => set("whatsapp", event.target.value)} placeholder="077 123 4567" />
          </FormField>
          <FormField id={field("address")} label="Address" error={error("address")}>
            <Input {...describedBy(field("address"), error("address"))} autoComplete="street-address" value={draft.address} maxLength={200}
              onChange={(event) => set("address", event.target.value)} placeholder="No. 12, Peradeniya Road" />
          </FormField>
          <FormField id={field("city")} label="Town" error={error("city")}>
            <Input {...describedBy(field("city"), error("city"))} value={draft.city} maxLength={80}
              onChange={(event) => set("city", event.target.value)} placeholder="Kandy" />
          </FormField>
        </div>
        <div className="flex flex-col gap-1.5">
          <p className="text-sm font-medium">Pin on the map</p>
          <LocationPicker value={draft.point} invalid={Boolean(error("point"))}
            onChange={(point, town) => setDraft((current) => ({ ...current, point, city: current.city || town?.name || "" }))} />
          {error("point") && <p className="text-xs text-destructive">{error("point")}</p>}
        </div>
      </Panel>

      <Panel title="Photos" description="JPEG, PNG or WebP, up to 8 MB each. A cover photo makes the station stand out in the finder.">
        <div className="grid gap-6 sm:grid-cols-[1fr_200px]">
          <PhotoField label="Cover photo" urls={draft.cover} onChange={(urls) => set("cover", urls)} max={1} aspect="aspect-[16/9]" />
          <PhotoField label="Logo" urls={draft.logo} onChange={(urls) => set("logo", urls)} max={1} aspect="aspect-square" />
        </div>
        <PhotoField label="Gallery" hint="Up to 12: the front, the bays, the waiting area." urls={draft.photos}
          onChange={(urls) => set("photos", urls)} max={12} />
      </Panel>

      <Panel title="Services and prices" description="Leave the price empty when it depends on the vehicle: the page says “Ask”.">
        {draft.services.length > 0 && (
          <ol className="flex flex-col gap-3">
            {draft.services.map((service, index) => (
              <li key={service.uid} className="grid gap-3 border p-3 sm:grid-cols-[minmax(0,2fr)_minmax(0,1fr)_minmax(0,1fr)_auto] sm:items-start">
                <FormField id={field(`service-${service.uid}`)} label="Service" error={error(`service-${index}`)}>
                  <Input {...describedBy(field(`service-${service.uid}`), error(`service-${index}`))} value={service.name} maxLength={80}
                    onChange={(event) => updateService(index, { name: event.target.value })} placeholder="Full service" />
                </FormField>
                <FormField id={field(`price-${service.uid}`)} label="Price (Rs)">
                  <Input id={field(`price-${service.uid}`)} inputMode="numeric" value={service.price} placeholder="Ask"
                    onChange={(event) => updateService(index, { price: event.target.value.replace(/[^\d.]/g, "") })} />
                </FormField>
                <FormField id={field(`minutes-${service.uid}`)} label="Takes (min)">
                  <Input id={field(`minutes-${service.uid}`)} inputMode="numeric" value={service.minutes}
                    onChange={(event) => updateService(index, { minutes: event.target.value.replace(/\D/g, "") })} />
                </FormField>
                <div className="flex gap-1 sm:pt-6">
                  <Button variant="ghost" size="icon" aria-label={`Move ${service.name || "service"} up`} disabled={index === 0}
                    onClick={() => moveService(index, -1)}><ArrowUpIcon /></Button>
                  <Button variant="ghost" size="icon" aria-label={`Move ${service.name || "service"} down`} disabled={index === draft.services.length - 1}
                    onClick={() => moveService(index, 1)}><ArrowDownIcon /></Button>
                  <Button variant="ghost" size="icon" aria-label={`Remove ${service.name || "service"}`}
                    onClick={() => set("services", draft.services.filter((_, i) => i !== index))}><Trash2Icon /></Button>
                </div>
                <Input aria-label="Description (optional)" className="sm:col-span-3" value={service.description} maxLength={300}
                  placeholder="What's included (optional)" onChange={(event) => updateService(index, { description: event.target.value })} />
              </li>
            ))}
          </ol>
        )}
        <Button variant="outline" className="w-fit" disabled={draft.services.length >= 40}
          onClick={() => set("services", [...draft.services, { uid: uuid(), name: "", description: "", price: "", minutes: "" }])}>
          <PlusIcon /> Add a service
        </Button>
      </Panel>

      {draft.types.includes("CHARGING") && (
        <Panel title="Chargers" description="Each kind of plug, its power and how many there are. Drivers filter by plug.">
          {draft.chargers.map((charger, index) => (
            <div key={charger.uid} className="grid gap-3 border p-3 sm:grid-cols-[1fr_1fr_1fr_auto] sm:items-start">
              <FormField id={field(`connector-${charger.uid}`)} label="Plug">
                <NativeSelect id={field(`connector-${charger.uid}`)} value={charger.connector}
                  onChange={(event) => updateCharger(index, { connector: event.target.value as Connector })}>
                  {CONNECTORS.map((connector) => <option key={connector} value={connector}>{CONNECTOR_LABELS[connector]}</option>)}
                </NativeSelect>
              </FormField>
              <FormField id={field(`kw-${charger.uid}`)} label="Power (kW)" error={error(`charger-${index}`)}>
                <Input {...describedBy(field(`kw-${charger.uid}`), error(`charger-${index}`))} inputMode="decimal" value={charger.powerKw}
                  onChange={(event) => updateCharger(index, { powerKw: event.target.value.replace(/[^\d.]/g, "") })} />
              </FormField>
              <FormField id={field(`count-${charger.uid}`)} label="How many">
                <Input id={field(`count-${charger.uid}`)} inputMode="numeric" value={charger.howMany}
                  onChange={(event) => updateCharger(index, { howMany: event.target.value.replace(/\D/g, "") })} />
              </FormField>
              <Button variant="ghost" size="icon" className="sm:mt-6" aria-label={`Remove the ${CONNECTOR_LABELS[charger.connector]} charger`}
                onClick={() => set("chargers", draft.chargers.filter((_, i) => i !== index))}><Trash2Icon /></Button>
            </div>
          ))}
          {error("chargers") && <p className="text-xs text-destructive">{error("chargers")}</p>}
          <Button variant="outline" className="w-fit" disabled={draft.chargers.length >= 20}
            onClick={() => set("chargers", [...draft.chargers, { uid: uuid(), connector: "CCS2", powerKw: "60", howMany: "1" }])}>
            <PlusIcon /> Add a charger
          </Button>
        </Panel>
      )}

      <Panel title="Opening hours" description="In Sri Lanka time. They give the open now sign and the times people can book.">
        <ul className="flex flex-col">
          {DAYS.map((day) => {
            const row = draft.hours[day];
            return (
              <li key={day} className="grid grid-cols-[7.5rem_1fr] items-center gap-3 border-b py-2.5 last:border-b-0 sm:grid-cols-[9rem_1fr]">
                <label className="flex items-center gap-2 text-sm font-medium">
                  <input type="checkbox" className="size-4 accent-primary" checked={row.open} onChange={(event) => updateDay(day, { open: event.target.checked })} />
                  {DAY_LABELS[day]}
                </label>
                {row.open ? (
                  <div className="flex flex-wrap items-center gap-2">
                    <Input type="time" aria-label={`${DAY_LABELS[day]} opens`} className="h-9 w-32" value={row.opens}
                      onChange={(event) => updateDay(day, { opens: event.target.value })} />
                    <span className="text-sm text-muted-foreground">to</span>
                    <Input type="time" aria-label={`${DAY_LABELS[day]} closes`} className="h-9 w-32" value={row.closes}
                      onChange={(event) => updateDay(day, { closes: event.target.value })} />
                    {error(`hours-${day}`) && <span className="text-xs text-destructive">{error(`hours-${day}`)}</span>}
                  </div>
                ) : <span className="text-sm text-muted-foreground">Closed</span>}
              </li>
            );
          })}
        </ul>
        <Button variant="link" className="h-auto w-fit p-0" onClick={copyMonday}>Use Monday&apos;s hours for every weekday</Button>
      </Panel>

      <Panel title="Bookings" description="People pick a time and ask; you accept or decline each request.">
        <label className="flex items-center gap-2.5 text-sm font-medium">
          <input type="checkbox" className="size-4 accent-primary" checked={draft.bookingsOpen} onChange={(event) => set("bookingsOpen", event.target.checked)} />
          Take bookings online
        </label>
        {draft.bookingsOpen && (
          <div className="grid gap-4 sm:grid-cols-2">
            <FormField id={field("bays")} label="Cars at the same time" hint="Bays or lifts. A time is full once you accept this many.">
              <Input {...describedBy(field("bays"))} type="number" min={1} max={20} value={draft.bays}
                onChange={(event) => set("bays", event.target.value)} />
            </FormField>
            <FormField id={field("slot")} label="Booking times every">
              <NativeSelect id={field("slot")} value={draft.slotMinutes} onChange={(event) => set("slotMinutes", Number(event.target.value) === 30 ? 30 : 60)}>
                <option value={30}>30 minutes</option>
                <option value={60}>Hour</option>
              </NativeSelect>
            </FormField>
          </div>
        )}
      </Panel>

      <div className="sticky bottom-0 z-10 -mx-1 flex flex-wrap items-center justify-between gap-3 border-t bg-background/95 px-1 py-4 backdrop-blur">
        <p className="text-sm text-muted-foreground">
          {station ? (dirty ? "You have unsaved changes." : "No changes yet.") : "An admin checks every new station once. Listing is free."}
        </p>
        <Button type="submit" size="lg" pending={saving} disabled={station != null && !dirty}>
          {station ? "Save changes" : "Send for approval"}
        </Button>
      </div>
    </form>
  );
}
