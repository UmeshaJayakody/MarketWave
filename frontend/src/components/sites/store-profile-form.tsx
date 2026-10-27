"use client";

import { useQueryClient } from "@tanstack/react-query";
import { LocateFixedIcon } from "lucide-react";
import { useState } from "react";
import { toast } from "sonner";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card, CardTitle } from "@/components/ui/card";
import { FormField } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage } from "@/lib/api/problem";
import { COUNTRIES } from "@/lib/auth/types";
import { storesApi, type ProfileInput } from "@/lib/sites/api";
import type { OpeningHours, StoreDetails } from "@/lib/sites/types";
import { useUnsavedChangesGuard } from "@/lib/use-unsaved-changes-guard";
import { StoreImageInput } from "./store-image-input";

const DAYS: { day: OpeningHours["day"]; label: string }[] = [
  { day: "MON", label: "Monday" }, { day: "TUE", label: "Tuesday" }, { day: "WED", label: "Wednesday" },
  { day: "THU", label: "Thursday" }, { day: "FRI", label: "Friday" }, { day: "SAT", label: "Saturday" }, { day: "SUN", label: "Sunday" },
];

const blank = (value: string | null | undefined) => value ?? "";
const optional = (value: string) => value.trim() || undefined;

/** The store profile: shown in the site header and footer, the contact and hours blocks, and next to ads. */
export function StoreProfileForm({ details }: { details: StoreDetails }) {
  const queryClient = useQueryClient();
  const { store } = details;
  const [form, setForm] = useState({
    name: store.name, tagline: blank(store.tagline), description: blank(store.description), logoUrl: blank(store.logoUrl),
    coverUrl: blank(store.coverUrl), phone: blank(store.phone), whatsapp: blank(store.whatsapp), email: blank(store.email),
    address: blank(store.address), city: blank(store.city), country: store.country,
    latitude: store.latitude?.toString() ?? "", longitude: store.longitude?.toString() ?? "",
    facebook: blank(store.social.facebook), instagram: blank(store.social.instagram), youtube: blank(store.social.youtube),
    tiktok: blank(store.social.tiktok),
  });
  const [hours, setHours] = useState<OpeningHours[]>(store.openingHours);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  // What was last saved, to ask before leaving with changes that weren't.
  const current = JSON.stringify({ form, hours });
  const [saved, setSaved] = useState(current);
  useUnsavedChangesGuard(current !== saved);
  const set = (field: keyof typeof form) => (event: { target: { value: string } }) => setForm({ ...form, [field]: event.target.value });

  const toggleDay = (day: OpeningHours["day"], open: boolean) =>
    setHours(open ? [...hours, { day, open: "08:30", close: "17:30" }] : hours.filter((h) => h.day !== day));
  const setTime = (day: OpeningHours["day"], key: "open" | "close", value: string) =>
    setHours(hours.map((h) => (h.day === day ? { ...h, [key]: value } : h)));

  const locate = () => navigator.geolocation?.getCurrentPosition(
    (position) => setForm({ ...form, latitude: position.coords.latitude.toFixed(6), longitude: position.coords.longitude.toFixed(6) }),
    () => toast.error("We couldn't get your location. Enter it by hand or leave it empty."),
  );

  const save = async (event: React.FormEvent) => {
    event.preventDefault();
    setSaving(true);
    setError(null);
    const input: ProfileInput = {
      name: form.name.trim(), tagline: optional(form.tagline), description: optional(form.description), logoUrl: optional(form.logoUrl),
      coverUrl: optional(form.coverUrl), phone: optional(form.phone), whatsapp: optional(form.whatsapp), email: optional(form.email),
      address: optional(form.address), city: optional(form.city), country: form.country,
      latitude: form.latitude ? Number(form.latitude) : undefined, longitude: form.longitude ? Number(form.longitude) : undefined,
      openingHours: hours,
      social: { facebook: optional(form.facebook), instagram: optional(form.instagram), youtube: optional(form.youtube), tiktok: optional(form.tiktok) },
    };
    try {
      const updated = await storesApi.updateProfile(store.id, input);
      queryClient.setQueryData(["stores", store.id], updated);
      void queryClient.invalidateQueries({ queryKey: ["stores", "mine"] });
      setSaved(current);
      toast.success("Profile saved. Your website shows the changes now.");
    } catch (failure) {
      setError(errorMessage(failure));
    } finally {
      setSaving(false);
    }
  };

  return (
    <form onSubmit={save} className="flex flex-col gap-6" noValidate>
      {error && <Alert variant="error">{error}</Alert>}
      <Card className="gap-4">
        <CardTitle>Store details</CardTitle>
        <div className="grid gap-4 sm:grid-cols-2">
          <FormField id="p-name" label="Name"><Input id="p-name" maxLength={80} value={form.name} onChange={set("name")} /></FormField>
          <FormField id="p-tagline" label="Tagline"><Input id="p-tagline" maxLength={140} value={form.tagline} onChange={set("tagline")} placeholder="Reconditioned imports since 2009" /></FormField>
        </div>
        <FormField id="p-description" label="About the store">
          <Textarea id="p-description" rows={4} maxLength={2000} value={form.description} onChange={set("description")} />
        </FormField>
        <div className="grid gap-4 sm:grid-cols-2">
          <StoreImageInput id="p-logo" storeId={store.id} label="Logo" aspect="aspect-square max-w-32" value={form.logoUrl}
            onChange={(value) => setForm({ ...form, logoUrl: value ?? "" })} />
          <StoreImageInput id="p-cover" storeId={store.id} label="Preview image for shared links" value={form.coverUrl}
            onChange={(value) => setForm({ ...form, coverUrl: value ?? "" })} />
        </div>
      </Card>

      <Card className="gap-4">
        <CardTitle>Contact and location</CardTitle>
        <div className="grid gap-4 sm:grid-cols-2">
          <FormField id="p-phone" label="Phone"><Input id="p-phone" type="tel" maxLength={30} value={form.phone} onChange={set("phone")} /></FormField>
          <FormField id="p-whatsapp" label="WhatsApp"><Input id="p-whatsapp" type="tel" maxLength={30} value={form.whatsapp} onChange={set("whatsapp")} /></FormField>
          <FormField id="p-email" label="Email"><Input id="p-email" type="email" maxLength={254} value={form.email} onChange={set("email")} /></FormField>
          <FormField id="p-address" label="Street address"><Input id="p-address" maxLength={200} value={form.address} onChange={set("address")} /></FormField>
          <FormField id="p-city" label="City"><Input id="p-city" maxLength={100} value={form.city} onChange={set("city")} /></FormField>
          <FormField id="p-country" label="Country">
            <NativeSelect id="p-country" value={form.country} onChange={set("country")}>
              {COUNTRIES.map((country) => <option key={country.code} value={country.code}>{country.name}</option>)}
            </NativeSelect>
          </FormField>
        </div>
        <div className="flex flex-wrap items-end gap-3">
          <FormField id="p-lat" label="Latitude"><Input id="p-lat" inputMode="decimal" className="w-36" value={form.latitude} onChange={set("latitude")} /></FormField>
          <FormField id="p-lng" label="Longitude"><Input id="p-lng" inputMode="decimal" className="w-36" value={form.longitude} onChange={set("longitude")} /></FormField>
          <Button type="button" variant="outline" onClick={locate}><LocateFixedIcon /> I am at the store</Button>
        </div>
        <p className="text-xs text-muted-foreground">The location puts a map on your contact page.</p>
      </Card>

      <Card className="gap-4">
        <CardTitle>Opening hours</CardTitle>
        <ul className="flex flex-col gap-2">
          {DAYS.map(({ day, label }) => {
            const entry = hours.find((h) => h.day === day);
            return (
              <li key={day} className="flex flex-wrap items-center gap-3">
                <label className="flex w-32 items-center gap-2 text-sm">
                  <input type="checkbox" className="size-4 accent-primary" checked={Boolean(entry)} onChange={(event) => toggleDay(day, event.target.checked)} />
                  {label}
                </label>
                {entry ? (
                  <>
                    <Input type="time" aria-label={`${label} opens`} className="w-32" value={entry.open} onChange={(event) => setTime(day, "open", event.target.value)} />
                    <span className="text-sm text-muted-foreground">to</span>
                    <Input type="time" aria-label={`${label} closes`} className="w-32" value={entry.close} onChange={(event) => setTime(day, "close", event.target.value)} />
                  </>
                ) : <span className="text-sm text-muted-foreground">Closed</span>}
              </li>
            );
          })}
        </ul>
      </Card>

      <Card className="gap-4">
        <CardTitle>Social links</CardTitle>
        <div className="grid gap-4 sm:grid-cols-2">
          {(["facebook", "instagram", "youtube", "tiktok"] as const).map((network) => (
            <FormField key={network} id={`p-${network}`} label={network[0].toUpperCase() + network.slice(1)}>
              <Input id={`p-${network}`} type="url" maxLength={300} placeholder="https://" value={form[network]} onChange={set(network)} />
            </FormField>
          ))}
        </div>
      </Card>

      <Button type="submit" size="lg" pending={saving} className="self-start">Save profile</Button>
    </form>
  );
}
