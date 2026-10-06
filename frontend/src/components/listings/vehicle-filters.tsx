"use client";

import { SlidersHorizontalIcon } from "lucide-react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useId, useState, type ChangeEvent, type FocusEvent, type FormEvent } from "react";
import { LocationFilter, type LocationChange } from "@/components/search/location-filter";
import { useSearchNavigation } from "@/components/search/search-transition";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { NativeSelect } from "@/components/ui/native-select";
import { Sheet, SheetContent, SheetTitle, SheetTrigger } from "@/components/ui/sheet";
import { toUrlEnum } from "@/lib/listings/filters";
import { useModels } from "@/lib/listings/hooks";
import type { Taxonomy } from "@/lib/listings/types";
import type { FacetValue, Facets } from "@/lib/search/types";

const MILEAGES = [10_000, 25_000, 50_000, 75_000, 100_000, 150_000, 200_000];
/** Params the form owns. Everything else in the URL (keywords, location, sort) is kept as is. */
const FORM_KEYS = ["category", "brand", "model", "body", "priceMin", "priceMax", "yearMin", "yearMax", "mileageMax", "fuel", "transmission", "condition", "availability"];
/** Changing these makes the dependent choice meaningless. */
const RESETS: Record<string, string[]> = { brand: ["model"], category: ["body"] };
const LOCATION_KEYS = ["near", "lat", "lng", "radiusKm"];

interface Option {
  value: string;
  label: string;
}

const counted = (label: string, count: number | undefined) => (count ? `${label} (${count.toLocaleString("en")})` : label);
const countOf = (facet: FacetValue[] | undefined, value: string) => facet?.find((entry) => entry.value === value)?.count;

/** Filter panel: a sidebar on desktop, a sheet on phones. The URL is the only state. */
export function VehicleFilters({ taxonomy, facets }: { taxonomy: Taxonomy; facets: Facets | null }) {
  const searchParams = useSearchParams();
  const [open, setOpen] = useState(false);
  const active = [...FORM_KEYS, "near", "lat"].filter((key) => searchParams.get(key)).length;

  return (
    <>
      <aside className="hidden lg:block" aria-label="Filters">
        <FilterForm taxonomy={taxonomy} facets={facets} />
      </aside>
      <Sheet open={open} onOpenChange={setOpen}>
        <SheetTrigger asChild>
          <Button variant="outline" className="lg:hidden">
            <SlidersHorizontalIcon /> Filters{active > 0 && ` (${active})`}
          </Button>
        </SheetTrigger>
        <SheetContent className="overflow-y-auto">
          <SheetTitle>Filters</SheetTitle>
          <FilterForm taxonomy={taxonomy} facets={facets} onApplied={() => setOpen(false)} />
        </SheetContent>
      </Sheet>
    </>
  );
}

/** "Min is more than max" for a range, or null when it is fine (either end may be empty). */
function rangeProblem(form: HTMLFormElement, min: string, max: string): string | null {
  const data = new FormData(form);
  const low = Number(data.get(min) || NaN);
  const high = Number(data.get(max) || NaN);
  return low > high ? "The lowest is more than the highest" : null;
}

function FilterForm({ taxonomy, facets, onApplied }: { taxonomy: Taxonomy; facets: Facets | null; onApplied?: () => void }) {
  const searchParams = useSearchParams();
  const { navigate: go } = useSearchNavigation();
  const prefix = useId();
  const id = (name: string) => `${prefix}-${name}`;
  const value = (name: string) => searchParams.get(name) ?? "";
  const [rangeErrors, setRangeErrors] = useState<Record<string, string | null>>({});

  const brand = taxonomy.brands.find((b) => b.slug === searchParams.get("brand"));
  const category = taxonomy.categories.find((c) => c.slug === searchParams.get("category"));
  const { data: models = [] } = useModels(brand?.id);
  const bodyTypes = taxonomy.bodyTypes.filter((body) => !category || body.categoryId === category.id);

  const navigate = (params: URLSearchParams) => {
    params.delete("cursor");
    params.delete("match");
    go(params.size ? `/vehicles?${params}` : "/vehicles");
  };

  /** Applies the form; false (and nothing applied) while a range reads min above max. */
  const apply = (form: HTMLFormElement, changed?: string): boolean => {
    const errors = { price: rangeProblem(form, "priceMin", "priceMax"), year: rangeProblem(form, "yearMin", "yearMax") };
    setRangeErrors(errors);
    if (errors.price || errors.year) return false;
    const params = new URLSearchParams(searchParams);
    const data = new FormData(form);
    for (const key of FORM_KEYS) {
      const text = String(data.get(key) ?? "").trim();
      if (text && !(changed && RESETS[changed]?.includes(key))) params.set(key, text);
      else params.delete(key);
    }
    if (params.toString() !== searchParams.toString()) navigate(params);
    return true;
  };

  const applyLocation = (change: LocationChange) => {
    const params = new URLSearchParams(searchParams);
    for (const key of LOCATION_KEYS) params.delete(key);
    for (const [key, text] of Object.entries(change)) if (text) params.set(key, text);
    // Nearest-first only makes sense with a place.
    if (!change.near && !change.lat && params.get("sort") === "nearest") params.delete("sort");
    navigate(params);
  };

  const onSelect = (event: ChangeEvent<HTMLSelectElement>) => apply(event.currentTarget.form!, event.currentTarget.name);
  const onSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (apply(event.currentTarget)) onApplied?.();
  };
  // Price and year apply when the visitor leaves the pair of boxes (or presses Enter), not on every
  // key: going from "min" to "max" does not search yet.
  const onRangeBlur = (event: FocusEvent<HTMLInputElement>) => {
    const pair = event.currentTarget.closest("fieldset");
    if (pair?.contains(event.relatedTarget as Node | null)) return;
    apply(event.currentTarget.form!);
  };

  const select = (name: string, labelText: string, options: Option[], placeholder: string) => (
    <div className="flex flex-col gap-1.5">
      <Label htmlFor={id(name)}>{labelText}</Label>
      <NativeSelect id={id(name)} name={name} defaultValue={value(name)} onChange={onSelect}>
        <option value="">{placeholder}</option>
        {options.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
      </NativeSelect>
    </div>
  );

  /** Values present in the results first (with counts), then the rest of the catalogue. */
  const grouped = (name: string, labelText: string, placeholder: string, inResults: FacetValue[], all: Option[], disabled = false) => {
    const present = new Set(inResults.map((entry) => entry.value));
    const others = all.filter((option) => !present.has(option.value));
    return (
      <div className="flex flex-col gap-1.5">
        <Label htmlFor={id(name)}>{labelText}</Label>
        <NativeSelect id={id(name)} name={name} defaultValue={value(name)} onChange={onSelect} disabled={disabled}>
          <option value="">{placeholder}</option>
          {inResults.length > 0 && (
            <optgroup label="In these results">
              {inResults.map((entry) => (
                <option key={`r-${entry.value}`} value={entry.value}>{counted(entry.label ?? entry.value, entry.count)}</option>
              ))}
            </optgroup>
          )}
          {others.length > 0 && (
            <optgroup label={inResults.length > 0 ? "Others" : "All"}>
              {others.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
            </optgroup>
          )}
        </NativeSelect>
      </div>
    );
  };

  const enumOptions = (options: { value: string; label: string }[], facet: FacetValue[] | undefined): Option[] =>
    options.map((o) => ({ value: toUrlEnum(o.value), label: counted(o.label, countOf(facet, o.value)) }));

  const range = (name: "price" | "year", labelText: string, min: string, max: string) => {
    const error = rangeErrors[name];
    const errorId = id(`${name}-error`);
    return (
      <fieldset className="flex flex-col gap-1.5" aria-describedby={error ? errorId : undefined}>
        <legend className="caps mb-2 text-muted-foreground">{labelText}</legend>
        <div className="grid grid-cols-2 gap-2">
          <Input aria-label={`${labelText} from`} name={min} type="number" inputMode="numeric" min={0} placeholder="Min"
            defaultValue={value(min)} onBlur={onRangeBlur} aria-invalid={error ? true : undefined} />
          <Input aria-label={`${labelText} to`} name={max} type="number" inputMode="numeric" min={0} placeholder="Max"
            defaultValue={value(max)} onBlur={onRangeBlur} aria-invalid={error ? true : undefined} />
        </div>
        {error && <p id={errorId} className="text-xs text-destructive">{error}</p>}
      </fieldset>
    );
  };

  return (
    <div className="flex flex-col gap-4">
      <LocationFilter
        key={`${value("near")}|${value("lat")}`}
        near={value("near") || undefined}
        lat={value("lat") || undefined}
        lng={value("lng") || undefined}
        radiusKm={value("radiusKm") || undefined}
        onChange={applyLocation}
      />
      {/* Re-keyed on every URL change so the uncontrolled inputs show the applied values. */}
      <form key={searchParams.toString()} onSubmit={onSubmit} className="flex flex-col gap-4" aria-label="Vehicle filters">
        {select("category", "Category", taxonomy.categories.map((c) => ({ value: c.slug, label: counted(c.name, countOf(facets?.category, c.slug)) })), "All categories")}
        {grouped("brand", "Make", "Any make", facets?.brand ?? [], taxonomy.brands.map((b) => ({ value: b.slug, label: b.name })))}
        {grouped("model", "Model", brand ? "Any model" : "Choose a make first", brand ? facets?.model ?? [] : [],
          models.map((m) => ({ value: m.slug, label: m.name })), !brand)}
        {select("body", "Body type", bodyTypes.map((b) => ({ value: b.slug, label: counted(b.name, countOf(facets?.bodyType, b.slug)) })), "Any body type")}
        {range("price", "Price", "priceMin", "priceMax")}
        {range("year", "Year", "yearMin", "yearMax")}
        {select("mileageMax", "Mileage up to", MILEAGES.map((km) => ({ value: String(km), label: `${km.toLocaleString("en")} km` })), "Any mileage")}
        {select("fuel", "Fuel", enumOptions(taxonomy.fuelTypes, facets?.fuelType), "Any fuel")}
        {select("transmission", "Transmission", enumOptions(taxonomy.transmissions, facets?.transmission), "Any transmission")}
        {select("condition", "Condition", enumOptions(taxonomy.conditions, facets?.condition), "Any condition")}
        {select("availability", "Availability", [{ value: "in-stock", label: "In stock" }, { value: "pre-order", label: "On pre-order (on its way)" }], "In stock or on pre-order")}
        <div className="flex gap-2">
          <Button type="submit" className="flex-1">Show results</Button>
          <Button variant="ghost" asChild>
            <Link href={value("q") ? `/vehicles?q=${encodeURIComponent(value("q"))}` : "/vehicles"} onClick={onApplied}>Clear</Link>
          </Button>
        </div>
      </form>
    </div>
  );
}
