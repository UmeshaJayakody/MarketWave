"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useId, useState, type FormEvent } from "react";
import { toast } from "sonner";
import { LocationPicker, type Point } from "@/components/stations/location-picker";
import { PhotoField } from "@/components/stations/photo-field";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { FormField, describedBy } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { OptionCard } from "@/components/ui/option-card";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage, isApiError } from "@/lib/api/problem";
import { refreshRentals } from "@/lib/rentals/actions";
import { rentalsApi } from "@/lib/rentals/api";
import { rentalKeys } from "@/lib/rentals/hooks";
import type { HostKind, OwnedHost } from "@/lib/rentals/types";

const PHONE = /^[+0-9 ()-]{7,30}$/;

/** The owner's rental profile: made once, then changed any time. Renters see it beside every vehicle. */
export function HostForm({ host, onSaved }: { host: OwnedHost | null; onSaved?: (host: OwnedHost) => void }) {
  const id = useId();
  const queryClient = useQueryClient();
  const [kind, setKind] = useState<HostKind>(host?.kind ?? "INDIVIDUAL");
  const [logo, setLogo] = useState<string[]>(host?.logoUrl ? [host.logoUrl] : []);
  const [cover, setCover] = useState<string[]>(host?.coverUrl ? [host.coverUrl] : []);
  const [point, setPoint] = useState<Point | null>(host ? { latitude: host.latitude, longitude: host.longitude } : null);
  const [city, setCity] = useState(host?.city ?? "");
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [serverProblems, setServerProblems] = useState<string[]>([]);
  const [saving, setSaving] = useState(false);
  const field = (name: string) => `${id}-${name}`;

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const text = (name: string) => String(data.get(name) ?? "").trim();
    const problems: Record<string, string> = {};
    if (text("name").length < 2) problems.name = "Enter your name or your business's";
    if (!PHONE.test(text("phone"))) problems.phone = "Enter a number renters can call";
    if (text("whatsapp") && !PHONE.test(text("whatsapp"))) problems.whatsapp = "Enter a WhatsApp number, or leave it empty";
    if (city.trim().length < 2) problems.city = "Enter the town";
    if (!point) problems.point = "Put the pin where renters collect vehicles";
    setErrors(problems);
    setServerProblems([]);
    if (Object.keys(problems).length > 0) return;
    setSaving(true);
    try {
      const saved = await rentalsApi.saveHost({
        name: text("name"), kind, about: text("about") || undefined, logoUrl: logo[0] ?? null, coverUrl: cover[0] ?? null,
        phone: text("phone"), whatsapp: text("whatsapp") || undefined, email: text("email") || undefined,
        address: text("address") || undefined, city: city.trim(), latitude: point!.latitude, longitude: point!.longitude,
        version: host?.version,
      });
      queryClient.setQueryData(rentalKeys.myHost, saved);
      await refreshRentals();
      toast.success(host ? "Profile saved" : "Profile ready. Now add your first vehicle.");
      onSaved?.(saved);
    } catch (failure) {
      if (isApiError(failure) && Array.isArray(failure.problem.violations)) setServerProblems(failure.problem.violations as string[]);
      toast.error(errorMessage(failure));
    } finally {
      setSaving(false);
    }
  };

  return (
    <form onSubmit={submit} noValidate className="flex flex-col gap-6">
      {serverProblems.length > 0 && (
        <Alert variant="error"><ul className="list-disc pl-5">{serverProblems.map((problem) => <li key={problem}>{problem}</li>)}</ul></Alert>
      )}
      <fieldset className="grid gap-2 sm:grid-cols-2">
        <legend className="mb-1.5 text-sm font-medium">You are</legend>
        <OptionCard name={field("kind")} label="A private owner" description="Renting out your own vehicle" checked={kind === "INDIVIDUAL"}
          onChange={() => setKind("INDIVIDUAL")} />
        <OptionCard name={field("kind")} label="A rental business" description="With a few vehicles or a fleet" checked={kind === "BUSINESS"}
          onChange={() => setKind("BUSINESS")} />
      </fieldset>
      <div className="grid gap-4 sm:grid-cols-2">
        <FormField id={field("name")} label={kind === "BUSINESS" ? "Business name" : "Your name"} error={errors.name}>
          <Input {...describedBy(field("name"), errors.name)} name="name" defaultValue={host?.name} maxLength={80} />
        </FormField>
        <FormField id={field("phone")} label="Phone" error={errors.phone}>
          <Input {...describedBy(field("phone"), errors.phone)} name="phone" type="tel" autoComplete="tel" defaultValue={host?.phone} />
        </FormField>
        <FormField id={field("whatsapp")} label="WhatsApp (optional)" error={errors.whatsapp}>
          <Input {...describedBy(field("whatsapp"), errors.whatsapp)} name="whatsapp" type="tel" defaultValue={host?.whatsapp ?? ""} />
        </FormField>
        <FormField id={field("email")} label="Email (optional)">
          <Input id={field("email")} name="email" type="email" defaultValue={host?.email ?? ""} />
        </FormField>
        <FormField id={field("address")} label="Address (optional)">
          <Input id={field("address")} name="address" defaultValue={host?.address ?? ""} maxLength={200} />
        </FormField>
        <FormField id={field("city")} label="Town" error={errors.city}>
          <Input {...describedBy(field("city"), errors.city)} value={city} onChange={(event) => setCity(event.target.value)} maxLength={80} />
        </FormField>
      </div>
      <FormField id={field("about")} label="About you (optional)" hint="How long you've rented out vehicles, your drivers, what renters can expect.">
        <Textarea {...describedBy(field("about"))} name="about" defaultValue={host?.about ?? ""} rows={4} maxLength={3000} />
      </FormField>
      <div className="flex flex-col gap-1.5">
        <p className="text-sm font-medium">Where renters collect vehicles</p>
        <LocationPicker value={point} invalid={Boolean(errors.point)}
          onChange={(next, town) => { setPoint(next); if (!city && town) setCity(town.name); }} />
        {errors.point && <p className="text-xs text-destructive">{errors.point}</p>}
      </div>
      <div className="grid gap-6 sm:grid-cols-[200px_1fr]">
        <PhotoField label="Logo or photo" urls={logo} onChange={setLogo} max={1} aspect="aspect-square" requestUpload={rentalsApi.upload} />
        <PhotoField label="Cover photo" urls={cover} onChange={setCover} max={1} aspect="aspect-[16/9]" requestUpload={rentalsApi.upload} />
      </div>
      <div className="flex justify-end border-t pt-4">
        <Button type="submit" size="lg" pending={saving}>{host ? "Save profile" : "Create profile"}</Button>
      </div>
    </form>
  );
}
