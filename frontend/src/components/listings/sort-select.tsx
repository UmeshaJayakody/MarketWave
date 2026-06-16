"use client";

import { useRouter, useSearchParams } from "next/navigation";
import { NativeSelect } from "@/components/ui/native-select";
import { SORTS } from "@/lib/listings/filters";

export function SortSelect() {
  const router = useRouter();
  const searchParams = useSearchParams();

  return (
    <label className="flex items-center gap-2 text-sm">
      <span className="shrink-0 text-muted-foreground">Sort by</span>
      <NativeSelect
        aria-label="Sort by"
        value={searchParams.get("sort") ?? "newest"}
        onChange={(event) => {
          const params = new URLSearchParams(searchParams);
          if (event.target.value === "newest") params.delete("sort");
          else params.set("sort", event.target.value);
          router.push(params.size ? `/vehicles?${params}` : "/vehicles", { scroll: false });
        }}
        className="h-9 w-48"
      >
        {SORTS.map((sort) => (
          <option key={sort.value} value={sort.value}>{sort.label}</option>
        ))}
      </NativeSelect>
    </label>
  );
}
