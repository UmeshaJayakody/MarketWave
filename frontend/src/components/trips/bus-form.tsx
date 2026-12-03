"use client";

import { useQueryClient } from "@tanstack/react-query";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useId, useState, type FormEvent, type ReactNode } from "react";
import { toast } from "sonner";
import { LocationPicker, type Point } from "@/components/stations/location-picker";
import { PhotoField } from "@/components/stations/photo-field";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { FormField, describedBy } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import { OptionCard } from "@/components/ui/option-card";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage, isApiError } from "@/lib/api/problem";
import { rentalsApi } from "@/lib/rentals/api";
import type { OwnedHost } from "@/lib/rentals/types";
import { refreshTrips } from "@/lib/trips/actions";
import { tripsApi } from "@/lib/trips/api";
import { AMENITIES, AMENITY_LABELS, LAYOUTS, LAYOUT_LABELS } from "@/lib/trips/format";
import { tripKeys } from "@/lib/trips/hooks";
import type { Amenity, BusInput, Crew, OwnedBus, SeatLayout } from "@/lib/trips/types";
import { AMENITY_ICONS } from "./parts";

function Panel({ title, description, children }: { title: string; description?: ReactNode; children: ReactNode }) {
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

const crewLine = (member: Crew) => `${member.name} · ${member.yearsExperience} years${member.role === "DRIVER" && member.licenceClass ? ` · licence ${member.licenceClass}` : ""}`;

/** Lists a bus with its driver and conductor (sent for approval), or edits one (live straight away once approved). */
export function BusForm({ host, crew, bus }: { host: OwnedHost; crew: Crew[]; bus?: OwnedBus }) {
  const id = useId();
  const router = useRouter();
  const queryClient = useQueryClient();
  const drivers = crew.filter((member) => member.role === "DRIVER");
  const conductors = crew.filter((member) => member.role === "CONDUCTOR");
  const [layout, setLayout] = useState<SeatLayout>(bus?.layout ?? "2x2");
  const [amenities, setAmenities] = useState<Amenity[]>(bus?.amenities ?? ["AIR_CONDITIONING"]);
  const [photos, setPhotos] = useState<string[]>(bus?.photos ?? []);
  const [point, setPoint] = useState<Point | null>(bus ? { latitude: bus.latitude, longitude: bus.longitude }
    : { latitude: host.latitude, longitude: host.longitude });
  const [city, setCity] = useState(bus?.city ?? host.city);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [serverProblems, setServerProblems] = useState<string[]>([]);
  const [saving, setSaving] = useState(false);
  const field = (name: string) => `${id}-${name}`;

  if (drivers.length === 0 || conductors.length === 0) {
    return (
      <Alert>
        Every bus travels with its own driver and conductor. Add {drivers.length === 0 && conductors.length === 0 ? "a driver and a conductor"
          : drivers.length === 0 ? "a driver" : "a conductor"} to your crew first.{" "}
        <Link href="/account/rentals/crew" className="font-medium underline">Your crew</Link>
      </Alert>
    );
  }

  const toggle = (amenity: Amenity) =>
    setAmenities((list) => (list.includes(amenity) ? list.filter((a) => a !== amenity) : [...list, amenity]));

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const text = (name: string) => String(data.get(name) ?? "").trim();
    const problems: Record<string, string> = {};
    if (text("name").length < 3) problems.name = "Give it a name, like “Hill Rider luxury coach”";
    if (!text("make")) problems.make = "Enter the make";
    if (!text("model")) problems.model = "Enter the model";
    const seats = Number(text("seats"));
    if (!(seats >= 10 && seats <= 80)) problems.seats = "10 to 80 seats";
    if (!(Number(text("perKmRate")) > 0)) problems.perKmRate = "Enter your price for a kilometre";
    if (!point) problems.point = "Put the pin where the bus is kept";
    setErrors(problems);
    setServerProblems([]);
    if (Object.keys(problems).length > 0) {
      toast.error("Some details need fixing. They're marked below.");
      return;
    }
    const input: BusInput = {
      name: text("name"), make: text("make"), model: text("model"), year: Number(text("year")), seats, layout, amenities, photos,
      description: text("description") || undefined, insurance: text("insurance") || undefined, routePermit: text("routePermit") || undefined,
      lastServiceOn: text("lastServiceOn") || null, city: city.trim(), latitude: point!.latitude, longitude: point!.longitude,
      perKmRate: Number(text("perKmRate")), minKmPerDay: Number(text("minKmPerDay") || 0), crewAllowance: Number(text("crewAllowance") || 0),
      overnightNote: text("overnightNote") || undefined, driverId: text("driverId"), conductorId: text("conductorId"), version: bus?.version,
    };
    setSaving(true);
    try {
      const saved = bus ? await tripsApi.update(bus.id, input) : await tripsApi.create(input);
      queryClient.setQueryData(tripKeys.manage(saved.id), saved);
      await queryClient.invalidateQueries({ queryKey: tripKeys.myBuses });
      await refreshTrips();
      if (bus) {
        toast.success(saved.status === "APPROVED" ? "Saved. The changes are live." : "Saved");
      } else {
        toast.success("Sent for approval", { description: "We'll let you know as soon as it takes trips, usually within a day." });
        router.push(`/account/rentals/buses/${saved.id}`);
      }
    } catch (failure) {
      if (isApiError(failure) && failure.status === 409) {
        toast.error("This bus changed since you opened it. Reload the page, then make your change again.");
      } else {
        if (isApiError(failure) && Array.isArray(failure.problem.violations)) setServerProblems(failure.problem.violations as string[]);
        toast.error(errorMessage(failure));
      }
    } finally {
      setSaving(false);
    }
  };

  return (
    <form onSubmit={submit} noValidate className="flex flex-col gap-6">
      {serverProblems.length > 0 && (
        <Alert variant="error"><ul className="list-disc pl-5">{serverProblems.map((problem) => <li key={problem}>{problem}</li>)}</ul></Alert>
      )}

      <Panel title="The bus">
        <FormField id={field("name")} label="Name" error={errors.name} hint="What travellers see first.">
          <Input {...describedBy(field("name"), errors.name)} name="name" defaultValue={bus?.name} maxLength={100} placeholder="Hill Rider luxury coach" />
        </FormField>
        <div className="grid gap-4 sm:grid-cols-4">
          <FormField id={field("make")} label="Make" error={errors.make}>
            <Input {...describedBy(field("make"), errors.make)} name="make" defaultValue={bus?.make} maxLength={40} placeholder="Mitsubishi" />
          </FormField>
          <FormField id={field("model")} label="Model" error={errors.model}>
            <Input {...describedBy(field("model"), errors.model)} name="model" defaultValue={bus?.model} maxLength={60} placeholder="Rosa" />
          </FormField>
          <FormField id={field("year")} label="Year">
            <Input id={field("year")} name="year" type="number" min={1970} defaultValue={bus?.year ?? 2018} />
          </FormField>
          <FormField id={field("seats")} label="Seats" error={errors.seats}>
            <Input {...describedBy(field("seats"), errors.seats)} name="seats" type="number" min={10} max={80} defaultValue={bus?.seats ?? 29} />
          </FormField>
        </div>
        <fieldset className="grid gap-2 sm:grid-cols-3">
          <legend className="mb-1.5 text-sm font-medium">Seats in a row</legend>
          {LAYOUTS.map((value) => (
            <OptionCard key={value} name={field("layout")} label={LAYOUT_LABELS[value]} checked={layout === value} onChange={() => setLayout(value)} />
          ))}
        </fieldset>
        <fieldset className="flex flex-col gap-2">
          <legend className="mb-1.5 text-sm font-medium">On board</legend>
          <div className="grid gap-2 sm:grid-cols-3">
            {AMENITIES.map((amenity) => {
              const Icon = AMENITY_ICONS[amenity];
              return (
                <label key={amenity} className="flex items-center gap-2.5 border bg-background px-3 py-2 text-sm has-[:checked]:border-primary">
                  <input type="checkbox" className="size-4 accent-primary" checked={amenities.includes(amenity)} onChange={() => toggle(amenity)} />
                  <Icon aria-hidden className="size-4 text-muted-foreground" /> {AMENITY_LABELS[amenity]}
                </label>
              );
            })}
          </div>
        </fieldset>
        <FormField id={field("description")} label="Description (optional)">
          <Textarea id={field("description")} name="description" rows={4} maxLength={3000} defaultValue={bus?.description ?? ""}
            placeholder="Comfort, legroom, what groups like about it" />
        </FormField>
        <PhotoField label="Photos" hint="Up to 12: outside, inside, the seats. The first is the cover." urls={photos} onChange={setPhotos} max={12}
          requestUpload={rentalsApi.upload} />
      </Panel>

      <Panel title="The crew" description={<>Travellers see both on the bus&apos;s page. <Link href="/account/rentals/crew" className="font-medium text-primary hover:underline">Manage your crew</Link></>}>
        <div className="grid gap-4 sm:grid-cols-2">
          <FormField id={field("driverId")} label="Driver">
            <NativeSelect id={field("driverId")} name="driverId" defaultValue={bus?.driverId ?? drivers[0].id}>
              {drivers.map((member) => <option key={member.id} value={member.id}>{crewLine(member)}</option>)}
            </NativeSelect>
          </FormField>
          <FormField id={field("conductorId")} label="Conductor">
            <NativeSelect id={field("conductorId")} name="conductorId" defaultValue={bus?.conductorId ?? conductors[0].id}>
              {conductors.map((member) => <option key={member.id} value={member.id}>{crewLine(member)}</option>)}
            </NativeSelect>
          </FormField>
        </div>
      </Panel>

      <Panel title="Prices" description="Each trip is priced by you; these rates suggest a starting point to you and travellers.">
        <div className="grid gap-4 sm:grid-cols-3">
          <FormField id={field("perKmRate")} label="A kilometre (Rs)" error={errors.perKmRate}>
            <Input {...describedBy(field("perKmRate"), errors.perKmRate)} name="perKmRate" inputMode="decimal" defaultValue={bus?.perKmRate ?? ""} />
          </FormField>
          <FormField id={field("minKmPerDay")} label="Km a day, at least" hint="Charged even on short days.">
            <Input {...describedBy(field("minKmPerDay"))} name="minKmPerDay" type="number" min={0} max={1000} defaultValue={bus?.minKmPerDay ?? 100} />
          </FormField>
          <FormField id={field("crewAllowance")} label="Crew allowance a day (Rs)" hint="The driver's and conductor's bata.">
            <Input {...describedBy(field("crewAllowance"))} name="crewAllowance" inputMode="numeric" defaultValue={bus?.crewAllowance ?? 0} />
          </FormField>
        </div>
        <FormField id={field("overnightNote")} label="Nights away (optional)" hint="Who arranges the crew's rooms and meals.">
          <Input {...describedBy(field("overnightNote"))} name="overnightNote" maxLength={300} defaultValue={bus?.overnightNote ?? ""}
            placeholder="We arrange the crew's rooms; you give them meals." />
        </FormField>
      </Panel>

      <Panel title="Papers, upkeep and base">
        <div className="grid gap-4 sm:grid-cols-3">
          <FormField id={field("insurance")} label="Insurance (optional)">
            <Input id={field("insurance")} name="insurance" maxLength={200} defaultValue={bus?.insurance ?? ""} placeholder="Full cover with passenger cover" />
          </FormField>
          <FormField id={field("routePermit")} label="Route permit (optional)">
            <Input id={field("routePermit")} name="routePermit" maxLength={200} defaultValue={bus?.routePermit ?? ""} placeholder="NTC tourist permit" />
          </FormField>
          <FormField id={field("lastServiceOn")} label="Last serviced (optional)">
            <Input id={field("lastServiceOn")} name="lastServiceOn" type="date" defaultValue={bus?.lastServiceOn ?? ""} />
          </FormField>
        </div>
        <FormField id={field("city")} label="Town" className="sm:max-w-xs">
          <Input id={field("city")} value={city} onChange={(event) => setCity(event.target.value)} maxLength={80} />
        </FormField>
        <div className="flex flex-col gap-1.5">
          <p className="text-sm font-medium">Pin where the bus is kept</p>
          <LocationPicker value={point} invalid={Boolean(errors.point)} place="the bus's base"
            onChange={(next, town) => { setPoint(next); if (town) setCity(town.name); }} />
          {errors.point && <p className="text-xs text-destructive">{errors.point}</p>}
        </div>
      </Panel>

      <div className="sticky bottom-0 z-10 -mx-1 flex flex-wrap items-center justify-between gap-3 border-t bg-background/95 px-1 py-4 backdrop-blur">
        <p className="text-sm text-muted-foreground">{bus ? "Changes go live as soon as you save." : "An admin checks each bus once. Listing is free."}</p>
        <Button type="submit" size="lg" pending={saving}>{bus ? "Save changes" : "Send for approval"}</Button>
      </div>
    </form>
  );
}
