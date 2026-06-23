"use client";

import { useRouter, useSearchParams } from "next/navigation";
import { NativeSelect } from "@/components/ui/native-select";
import { sortsFor } from "@/lib/listings/filters";

export function SortSelect() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const { options, current } = sortsFor({
    q: searchParams.get("q") ?? undefined,
    near: searchParams.get("near") ?? undefined,
    lat: searchParams.get("lat") ?? undefined,
    sort: searchParams.get("sort") ?? undefined,
  });

  return (
    <label className="flex items-center gap-2 text-sm">
      <span className="shrink-0 text-muted-foreground">Sort by</span>
      <NativeSelect
        aria-label="Sort by"
        value={current}
        onChange={(event) => {
          const params = new URLSearchParams(searchParams);
          params.set("sort", event.target.value);
          params.delete("cursor");
          router.push(`/vehicles?${params}`, { scroll: false });
        }}
        className="h-9 w-52"
      >
        {options.map((sort) => <option key={sort.value} value={sort.value}>{sort.label}</option>)}
      </NativeSelect>
    </label>
  );
}
