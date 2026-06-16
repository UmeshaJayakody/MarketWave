"use client";

import { SlidersHorizontalIcon } from "lucide-react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { useId, useState, type ChangeEvent, type FormEvent } from "react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { NativeSelect } from "@/components/ui/native-select";
import { Sheet, SheetContent, SheetTitle, SheetTrigger } from "@/components/ui/sheet";
import { toUrlEnum } from "@/lib/listings/filters";
import { useModels } from "@/lib/listings/hooks";
import type { Taxonomy } from "@/lib/listings/types";

const MILEAGES = [10_000, 25_000, 50_000, 75_000, 100_000, 150_000, 200_000];
/** Params owned by the filter form (sort is set by the results header). */
const FILTER_KEYS = ["q", "category", "brand", "model", "body", "priceMin", "priceMax", "yearMin", "yearMax", "mileageMax", "fuel", "transmission", "condition", "city"];
/** Changing these makes the dependent choice meaningless. */
const RESETS: Record<string, string[]> = { brand: ["model"], category: ["body"] };

/** Filter panel: a sidebar on desktop, a sheet on phones. The URL is the only state. */
export function VehicleFilters({ taxonomy }: { taxonomy: Taxonomy }) {
  const searchParams = useSearchParams();
  const [open, setOpen] = useState(false);
  const active = FILTER_KEYS.filter((key) => key !== "q" && searchParams.get(key)).length;

  return (
    <>
      <aside className="hidden lg:block" aria-label="Filters">
        <FilterForm taxonomy={taxonomy} />
      </aside>
      <Sheet open={open} onOpenChange={setOpen}>
        <SheetTrigger asChild>
          <Button variant="outline" className="lg:hidden">
            <SlidersHorizontalIcon /> Filters{active > 0 && ` (${active})`}
          </Button>
        </SheetTrigger>
        <SheetContent className="overflow-y-auto">
          <SheetTitle>Filters</SheetTitle>
          <FilterForm taxonomy={taxonomy} onApplied={() => setOpen(false)} />
        </SheetContent>
      </Sheet>
    </>
  );
}

function FilterForm({ taxonomy, onApplied }: { taxonomy: Taxonomy; onApplied?: () => void }) {
  const router = useRouter();
  const searchParams = useSearchParams();
  const prefix = useId();
  const id = (name: string) => `${prefix}-${name}`;
  const value = (name: string) => searchParams.get(name) ?? "";

  const brand = taxonomy.brands.find((b) => b.slug === searchParams.get("brand"));
  const category = taxonomy.categories.find((c) => c.slug === searchParams.get("category"));
  const { data: models = [] } = useModels(brand?.id);
  const bodyTypes = taxonomy.bodyTypes.filter((body) => !category || body.categoryId === category.id);
  const popular = taxonomy.brands.filter((b) => b.popular);

  const apply = (form: HTMLFormElement, changed?: string) => {
    const params = new URLSearchParams();
    for (const [key, raw] of new FormData(form)) {
      const text = String(raw).trim();
      if (text && !(changed && RESETS[changed]?.includes(key))) params.set(key, text);
    }
    const sort = searchParams.get("sort");
    if (sort) params.set("sort", sort);
    router.push(params.size ? `/vehicles?${params}` : "/vehicles", { scroll: false });
  };

  const onSelect = (event: ChangeEvent<HTMLSelectElement>) => apply(event.currentTarget.form!, event.currentTarget.name);
  const onSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    apply(event.currentTarget);
    onApplied?.();
  };

  const select = (name: string, labelText: string, options: { value: string; label: string }[], placeholder: string) => (
    <div className="flex flex-col gap-1.5">
      <Label htmlFor={id(name)}>{labelText}</Label>
      <NativeSelect id={id(name)} name={name} defaultValue={value(name)} onChange={onSelect}>
        <option value="">{placeholder}</option>
        {options.map((option) => (
          <option key={option.value} value={option.value}>{option.label}</option>
        ))}
      </NativeSelect>
    </div>
  );

  const range = (name: string, labelText: string, min: string, max: string) => (
    <fieldset className="flex flex-col gap-1.5">
      <legend className="mb-1.5 text-sm font-medium">{labelText}</legend>
      <div className="grid grid-cols-2 gap-2">
        <Input aria-label={`${labelText} from`} name={min} type="number" inputMode="numeric" min={0} placeholder="Min" defaultValue={value(min)} />
        <Input aria-label={`${labelText} to`} name={max} type="number" inputMode="numeric" min={0} placeholder="Max" defaultValue={value(max)} />
      </div>
    </fieldset>
  );

  return (
    // Re-keyed on every URL change so the uncontrolled inputs show the applied values.
    <form key={searchParams.toString()} onSubmit={onSubmit} className="flex flex-col gap-4" role="search">
      <div className="flex flex-col gap-1.5">
        <Label htmlFor={id("q")}>Keywords</Label>
        <Input id={id("q")} name="q" type="search" placeholder="e.g. Aqua G grade" defaultValue={value("q")} />
      </div>
      {select("category", "Category", taxonomy.categories.map((c) => ({ value: c.slug, label: c.name })), "All categories")}
      <div className="flex flex-col gap-1.5">
        <Label htmlFor={id("brand")}>Make</Label>
        <NativeSelect id={id("brand")} name="brand" defaultValue={value("brand")} onChange={onSelect}>
          <option value="">Any make</option>
          {popular.length > 0 && (
            <optgroup label="Popular">
              {popular.map((b) => <option key={`p-${b.id}`} value={b.slug}>{b.name}</option>)}
            </optgroup>
          )}
          <optgroup label="All makes">
            {taxonomy.brands.map((b) => <option key={b.id} value={b.slug}>{b.name}</option>)}
          </optgroup>
        </NativeSelect>
      </div>
      <div className="flex flex-col gap-1.5">
        <Label htmlFor={id("model")}>Model</Label>
        <NativeSelect id={id("model")} name="model" defaultValue={value("model")} onChange={onSelect} disabled={!brand}>
          <option value="">{brand ? "Any model" : "Choose a make first"}</option>
          {models.map((m) => <option key={m.id} value={m.slug}>{m.name}</option>)}
          {/* Keep the applied model selectable while the list loads. */}
          {brand && value("model") && !models.some((m) => m.slug === value("model")) && <option value={value("model")}>{value("model")}</option>}
        </NativeSelect>
      </div>
      {select("body", "Body type", bodyTypes.map((b) => ({ value: b.slug, label: b.name })), "Any body type")}
      {range("price", "Price", "priceMin", "priceMax")}
      {range("year", "Year", "yearMin", "yearMax")}
      {select("mileageMax", "Mileage up to", MILEAGES.map((km) => ({ value: String(km), label: `${km.toLocaleString("en")} km` })), "Any mileage")}
      {select("fuel", "Fuel", taxonomy.fuelTypes.map((o) => ({ value: toUrlEnum(o.value), label: o.label })), "Any fuel")}
      {select("transmission", "Transmission", taxonomy.transmissions.map((o) => ({ value: toUrlEnum(o.value), label: o.label })), "Any transmission")}
      {select("condition", "Condition", taxonomy.conditions.map((o) => ({ value: toUrlEnum(o.value), label: o.label })), "Any condition")}
      <div className="flex flex-col gap-1.5">
        <Label htmlFor={id("city")}>City</Label>
        <Input id={id("city")} name="city" placeholder="e.g. Kandy" defaultValue={value("city")} />
      </div>
      <div className="flex gap-2">
        <Button type="submit" className="flex-1">Show results</Button>
        <Button variant="ghost" asChild>
          <Link href="/vehicles" onClick={onApplied}>Clear</Link>
        </Button>
      </div>
    </form>
  );
}
