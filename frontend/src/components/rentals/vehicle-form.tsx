"use client";

import { useQueryClient } from "@tanstack/react-query";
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
import { refreshRentals } from "@/lib/rentals/actions";
import { rentalsApi } from "@/lib/rentals/api";
import { CATEGORIES, CATEGORY_LABELS, FUEL_LABELS, TRANSMISSION_LABELS } from "@/lib/rentals/format";
import { rentalKeys } from "@/lib/rentals/hooks";
import type { DriverOption, Fuel, OwnedHost, OwnedVehicle, Transmission, VehicleCategory, VehicleInput } from "@/lib/rentals/types";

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

const DRIVERS: { value: DriverOption; label: string; description: string }[] = [
  { value: "SELF_DRIVE", label: "Self-drive", description: "Renters drive it themselves" },
  { value: "WITH_DRIVER", label: "With my driver", description: "Always comes with your driver" },
  { value: "EITHER", label: "Either", description: "Renters choose" },
];

const num = (text: string) => (text.trim() === "" ? null : Number(text));

/** Lists a vehicle for rent (sent for approval) or edits one (live straight away once approved). */
export function VehicleForm({ host, vehicle }: { host: OwnedHost; vehicle?: OwnedVehicle }) {
  const id = useId();
  const router = useRouter();
  const queryClient = useQueryClient();
  const [category, setCategory] = useState<VehicleCategory>(vehicle?.category ?? "CAR");
  const [driver, setDriver] = useState<DriverOption>(vehicle?.driverOption ?? "SELF_DRIVE");
  const [photos, setPhotos] = useState<string[]>(vehicle?.photos ?? []);
  const [point, setPoint] = useState<Point | null>(vehicle ? { latitude: vehicle.latitude, longitude: vehicle.longitude }
    : { latitude: host.latitude, longitude: host.longitude });
  const [city, setCity] = useState(vehicle?.city ?? host.city);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [serverProblems, setServerProblems] = useState<string[]>([]);
  const [saving, setSaving] = useState(false);
  const field = (name: string) => `${id}-${name}`;
  const withDriver = driver !== "SELF_DRIVE";

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const text = (name: string) => String(data.get(name) ?? "").trim();
    const problems: Record<string, string> = {};
    if (text("title").length < 3) problems.title = "Give it a title, like “Toyota Axio 2018, automatic”";
    if (!text("make")) problems.make = "Enter the make";
    if (!text("model")) problems.model = "Enter the model";
    if (!(Number(text("dailyRate")) >= 100)) problems.dailyRate = "Enter the price for a day";
    if (withDriver && !(Number(text("driverDailyRate")) >= 100)) problems.driverDailyRate = "Enter the driver's price for a day";
    if (!point) problems.point = "Put the pin where renters collect it";
    if (Number(text("maxDays")) < Number(text("minDays"))) problems.maxDays = "At least the minimum";
    setErrors(problems);
    setServerProblems([]);
    if (Object.keys(problems).length > 0) {
      toast.error("Some details need fixing. They're marked below.");
      return;
    }
    const input: VehicleInput = {
      title: text("title"), category, make: text("make"), model: text("model"), year: Number(text("year")),
      transmission: text("transmission") as Transmission, fuel: text("fuel") as Fuel, seats: Number(text("seats")),
      luggage: num(text("luggage")), airConditioned: data.get("ac") === "on",
      features: text("features").split(/[\n,]/).map((feature) => feature.trim()).filter(Boolean),
      photos, description: text("description") || undefined, city: city.trim(), latitude: point!.latitude, longitude: point!.longitude,
      dailyRate: Number(text("dailyRate")), weeklyRate: num(text("weeklyRate")), kmPerDay: num(text("kmPerDay")),
      extraKmRate: num(text("extraKmRate")), deposit: num(text("deposit")), driverOption: driver,
      driverDailyRate: withDriver ? num(text("driverDailyRate")) : null, minAge: num(text("minAge")),
      licenceYears: num(text("licenceYears")), rules: text("rules") || undefined, minDays: Number(text("minDays")),
      maxDays: Number(text("maxDays")), version: vehicle?.version,
    };
    setSaving(true);
    try {
      const saved = vehicle ? await rentalsApi.update(vehicle.id, input) : await rentalsApi.create(input);
      queryClient.setQueryData(rentalKeys.manage(saved.id), saved);
      await queryClient.invalidateQueries({ queryKey: rentalKeys.myVehicles });
      await refreshRentals();
      if (vehicle) {
        toast.success(saved.status === "APPROVED" ? "Saved. The changes are live." : "Saved");
      } else {
        toast.success("Sent for approval", { description: "We'll let you know as soon as it's up for rent, usually within a day." });
        router.push(`/account/rentals/vehicles/${saved.id}`);
      }
    } catch (failure) {
      if (isApiError(failure) && failure.status === 409) {
        toast.error("This vehicle changed since you opened it. Reload the page, then make your change again.");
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

      <Panel title="The vehicle">
        <FormField id={field("title")} label="Title" error={errors.title} hint="What renters see first: make, model, year and what stands out.">
          <Input {...describedBy(field("title"), errors.title)} name="title" defaultValue={vehicle?.title} maxLength={100}
            placeholder="Toyota Axio 2018, automatic" />
        </FormField>
        <div className="grid gap-4 sm:grid-cols-3">
          <FormField id={field("category")} label="Kind">
            <NativeSelect id={field("category")} value={category} onChange={(event) => setCategory(event.target.value as VehicleCategory)}>
              {CATEGORIES.map((value) => <option key={value} value={value}>{CATEGORY_LABELS[value]}</option>)}
            </NativeSelect>
          </FormField>
          <FormField id={field("make")} label="Make" error={errors.make}>
            <Input {...describedBy(field("make"), errors.make)} name="make" defaultValue={vehicle?.make} maxLength={40} placeholder="Toyota" />
          </FormField>
          <FormField id={field("model")} label="Model" error={errors.model}>
            <Input {...describedBy(field("model"), errors.model)} name="model" defaultValue={vehicle?.model} maxLength={60} placeholder="Axio" />
          </FormField>
          <FormField id={field("year")} label="Year">
            <Input id={field("year")} name="year" type="number" min={1950} defaultValue={vehicle?.year ?? 2018} />
          </FormField>
          <FormField id={field("transmission")} label="Gearbox">
            <NativeSelect id={field("transmission")} name="transmission" defaultValue={vehicle?.transmission ?? "AUTOMATIC"}>
              {(["AUTOMATIC", "MANUAL"] as const).map((value) => <option key={value} value={value}>{TRANSMISSION_LABELS[value]}</option>)}
            </NativeSelect>
          </FormField>
          <FormField id={field("fuel")} label="Fuel">
            <NativeSelect id={field("fuel")} name="fuel" defaultValue={vehicle?.fuel ?? "PETROL"}>
              {(["PETROL", "DIESEL", "HYBRID", "ELECTRIC"] as const).map((value) => <option key={value} value={value}>{FUEL_LABELS[value]}</option>)}
            </NativeSelect>
          </FormField>
          <FormField id={field("seats")} label="Seats">
            <Input id={field("seats")} name="seats" type="number" min={1} max={80} defaultValue={vehicle?.seats ?? 5} />
          </FormField>
          <FormField id={field("luggage")} label="Bags (optional)">
            <Input id={field("luggage")} name="luggage" type="number" min={0} max={50} defaultValue={vehicle?.luggage ?? ""} />
          </FormField>
          <label className="flex items-center gap-2.5 self-end pb-3 text-sm font-medium">
            <input type="checkbox" name="ac" className="size-4 accent-primary" defaultChecked={vehicle?.airConditioned ?? true} />
            Air conditioning
          </label>
        </div>
        <FormField id={field("features")} label="Features (optional)" hint="One per line or separated by commas: Bluetooth, reverse camera, child seat.">
          <Textarea {...describedBy(field("features"))} name="features" rows={2} defaultValue={vehicle?.features.join(", ") ?? ""} />
        </FormField>
        <FormField id={field("description")} label="Description (optional)">
          <Textarea id={field("description")} name="description" rows={4} maxLength={3000} defaultValue={vehicle?.description ?? ""} />
        </FormField>
        <PhotoField label="Photos" hint="Up to 12: outside, inside, the boot. The first is the cover." urls={photos} onChange={setPhotos} max={12}
          requestUpload={rentalsApi.upload} />
      </Panel>

      <Panel title="Prices" description="Renters pay you directly. Leave a field empty when it doesn't apply.">
        <div className="grid gap-4 sm:grid-cols-3">
          <FormField id={field("dailyRate")} label="A day (Rs)" error={errors.dailyRate}>
            <Input {...describedBy(field("dailyRate"), errors.dailyRate)} name="dailyRate" inputMode="numeric" defaultValue={vehicle?.dailyRate ?? ""} />
          </FormField>
          <FormField id={field("weeklyRate")} label="A week (Rs, optional)" hint="Charged for each full week.">
            <Input {...describedBy(field("weeklyRate"))} name="weeklyRate" inputMode="numeric" defaultValue={vehicle?.weeklyRate ?? ""} />
          </FormField>
          <FormField id={field("deposit")} label="Deposit (Rs, optional)" hint="Returned after the rental.">
            <Input {...describedBy(field("deposit"))} name="deposit" inputMode="numeric" defaultValue={vehicle?.deposit ?? ""} />
          </FormField>
          <FormField id={field("kmPerDay")} label="Km a day included" hint="Empty for no limit.">
            <Input {...describedBy(field("kmPerDay"))} name="kmPerDay" inputMode="numeric" defaultValue={vehicle?.kmPerDay ?? ""} />
          </FormField>
          <FormField id={field("extraKmRate")} label="Each extra km (Rs)">
            <Input id={field("extraKmRate")} name="extraKmRate" inputMode="numeric" defaultValue={vehicle?.extraKmRate ?? ""} />
          </FormField>
        </div>
        <fieldset className="grid gap-2 sm:grid-cols-3">
          <legend className="mb-1.5 text-sm font-medium">Driver</legend>
          {DRIVERS.map((option) => (
            <OptionCard key={option.value} name={field("driver")} label={option.label} description={option.description}
              checked={driver === option.value} onChange={() => setDriver(option.value)} />
          ))}
        </fieldset>
        {withDriver && (
          <FormField id={field("driverDailyRate")} label="Driver, a day (Rs)" error={errors.driverDailyRate} className="sm:max-w-xs">
            <Input {...describedBy(field("driverDailyRate"), errors.driverDailyRate)} name="driverDailyRate" inputMode="numeric"
              defaultValue={vehicle?.driverDailyRate ?? ""} />
          </FormField>
        )}
      </Panel>

      <Panel title="Rules and where to collect it">
        <div className="grid gap-4 sm:grid-cols-4">
          <FormField id={field("minDays")} label="Fewest days">
            <Input id={field("minDays")} name="minDays" type="number" min={1} max={60} defaultValue={vehicle?.minDays ?? 1} />
          </FormField>
          <FormField id={field("maxDays")} label="Most days" error={errors.maxDays}>
            <Input {...describedBy(field("maxDays"), errors.maxDays)} name="maxDays" type="number" min={1} max={365} defaultValue={vehicle?.maxDays ?? 30} />
          </FormField>
          {driver !== "WITH_DRIVER" && (
            <>
              <FormField id={field("minAge")} label="Driver's age, at least">
                <Input id={field("minAge")} name="minAge" type="number" min={16} max={80} defaultValue={vehicle?.minAge ?? 23} />
              </FormField>
              <FormField id={field("licenceYears")} label="Licence held, years">
                <Input id={field("licenceYears")} name="licenceYears" type="number" min={0} max={50} defaultValue={vehicle?.licenceYears ?? 2} />
              </FormField>
            </>
          )}
        </div>
        <FormField id={field("rules")} label="Anything else renters should know (optional)">
          <Textarea id={field("rules")} name="rules" rows={2} maxLength={1000} defaultValue={vehicle?.rules ?? ""}
            placeholder="No smoking. Return with a full tank." />
        </FormField>
        <FormField id={field("city")} label="Town" className="sm:max-w-xs">
          <Input id={field("city")} value={city} onChange={(event) => setCity(event.target.value)} maxLength={80} />
        </FormField>
        <div className="flex flex-col gap-1.5">
          <p className="text-sm font-medium">Pin where renters collect it</p>
          <LocationPicker value={point} invalid={Boolean(errors.point)} place="the pickup point" onChange={(next, town) => { setPoint(next); if (town) setCity(town.name); }} />
          {errors.point && <p className="text-xs text-destructive">{errors.point}</p>}
        </div>
      </Panel>

      <div className="sticky bottom-0 z-10 -mx-1 flex flex-wrap items-center justify-between gap-3 border-t bg-background/95 px-1 py-4 backdrop-blur">
        <p className="text-sm text-muted-foreground">{vehicle ? "Changes go live as soon as you save." : "An admin checks each vehicle once. Listing is free."}</p>
        <Button type="submit" size="lg" pending={saving}>{vehicle ? "Save changes" : "Send for approval"}</Button>
      </div>
    </form>
  );
}
