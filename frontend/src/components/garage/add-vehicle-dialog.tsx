"use client";

import { useQueryClient } from "@tanstack/react-query";
import { PlusIcon } from "lucide-react";
import { useState, type FormEvent } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { FormField } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import { errorMessage } from "@/lib/api/problem";
import { garageApi, garageKeys } from "@/lib/garage/api";
import { useModels, useTaxonomy } from "@/lib/listings/hooks";
import type { Condition, FuelType, Transmission } from "@/lib/listings/types";

const EMPTY = { brandId: "", modelId: "", year: "", mileageKm: "", fuelType: "", transmission: "", condition: "USED", nickname: "" };

/** Adds a vehicle you own; it is valued from similar live ads as soon as it is saved. */
export function AddVehicleDialog() {
  const queryClient = useQueryClient();
  const taxonomy = useTaxonomy();
  const [open, setOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const [form, setForm] = useState(EMPTY);
  const models = useModels(form.brandId ? Number(form.brandId) : undefined);
  const set = (patch: Partial<typeof EMPTY>) => setForm({ ...form, ...patch });

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setBusy(true);
    try {
      await garageApi.add({
        brandId: Number(form.brandId),
        modelId: Number(form.modelId),
        year: Number(form.year),
        mileageKm: form.mileageKm ? Number(form.mileageKm) : undefined,
        fuelType: (form.fuelType || undefined) as FuelType | undefined,
        transmission: (form.transmission || undefined) as Transmission | undefined,
        condition: (form.condition || undefined) as Condition | undefined,
        nickname: form.nickname.trim() || undefined,
      });
      void queryClient.invalidateQueries({ queryKey: garageKeys.all });
      toast.success("Added to My Garage");
      setForm(EMPTY);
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
        <Button><PlusIcon /> Add a vehicle</Button>
      </DialogTrigger>
      <DialogContent>
        <DialogTitle>Add a vehicle you own</DialogTitle>
        <DialogDescription>We estimate what it would sell for from similar vehicles listed now. Nothing is published.</DialogDescription>
        <form onSubmit={submit} className="grid gap-4 sm:grid-cols-2">
          <FormField id="garage-brand" label="Make">
            <NativeSelect id="garage-brand" required value={form.brandId} onChange={(event) => set({ brandId: event.target.value, modelId: "" })}>
              <option value="">Choose a make</option>
              {taxonomy.data?.brands.map((brand) => <option key={brand.id} value={brand.id}>{brand.name}</option>)}
            </NativeSelect>
          </FormField>
          <FormField id="garage-model" label="Model">
            <NativeSelect id="garage-model" required disabled={!form.brandId} value={form.modelId}
              onChange={(event) => set({ modelId: event.target.value })}>
              <option value="">{form.brandId ? "Choose a model" : "Choose a make first"}</option>
              {models.data?.map((model) => <option key={model.id} value={model.id}>{model.name}</option>)}
            </NativeSelect>
          </FormField>
          <FormField id="garage-year" label="Year">
            <Input id="garage-year" type="number" required min={1950} max={2100} inputMode="numeric" value={form.year}
              onChange={(event) => set({ year: event.target.value })} />
          </FormField>
          <FormField id="garage-mileage" label="Mileage (km)">
            <Input id="garage-mileage" type="number" min={0} inputMode="numeric" value={form.mileageKm}
              onChange={(event) => set({ mileageKm: event.target.value })} />
          </FormField>
          <FormField id="garage-fuel" label="Fuel">
            <NativeSelect id="garage-fuel" value={form.fuelType} onChange={(event) => set({ fuelType: event.target.value })}>
              <option value="">Not sure</option>
              {taxonomy.data?.fuelTypes.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
            </NativeSelect>
          </FormField>
          <FormField id="garage-transmission" label="Gearbox">
            <NativeSelect id="garage-transmission" value={form.transmission} onChange={(event) => set({ transmission: event.target.value })}>
              <option value="">Not sure</option>
              {taxonomy.data?.transmissions.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
            </NativeSelect>
          </FormField>
          <FormField id="garage-nickname" label="Name (optional)" className="sm:col-span-2">
            <Input id="garage-nickname" maxLength={60} placeholder="The family car" value={form.nickname}
              onChange={(event) => set({ nickname: event.target.value })} />
          </FormField>
          <Button type="submit" disabled={busy} className="sm:col-span-2">{busy ? "Adding..." : "Add to My Garage"}</Button>
        </form>
      </DialogContent>
    </Dialog>
  );
}
