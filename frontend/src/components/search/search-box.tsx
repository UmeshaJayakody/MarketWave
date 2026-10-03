"use client";

import { SearchIcon } from "lucide-react";
import { useRouter } from "next/navigation";
import { useEffect, useId, useState, type KeyboardEvent } from "react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { searchApi } from "@/lib/search/api";
import type { Suggestion } from "@/lib/search/types";
import { cn } from "@/lib/utils";

/** Filters a new keyword search keeps from the current one (where, not what). */
const KEPT_ON_NEW_SEARCH = ["near", "lat", "lng", "radiusKm", "country"];

/**
 * Search with make/model suggestions as you type (an ARIA combobox). Picking a suggestion
 * filters by make and model exactly. Pressing Enter reads the words first: "family SUV under
 * 8 million near Kandy" becomes those filters, with "family" left to rank by. Words that read
 * as nothing are a plain keyword search.
 */
export function SearchBox({
  defaultValue = "",
  current,
  size = "default",
  autoFocus,
}: {
  defaultValue?: string;
  /** The current search's parameters, so location filters survive a new keyword search. */
  current?: Record<string, string>;
  size?: "default" | "lg";
  autoFocus?: boolean;
}) {
  const router = useRouter();
  const listId = useId();
  const [text, setText] = useState(defaultValue);
  const [suggestions, setSuggestions] = useState<Suggestion[]>([]);
  const [open, setOpen] = useState(false);
  const [active, setActive] = useState(-1);
  const [reading, setReading] = useState(false);

  useEffect(() => {
    const input = text.trim();
    if (input.length < 2) return;
    const controller = new AbortController();
    // Debounced: one request per pause in typing, and stale responses are cancelled.
    const timer = setTimeout(() => {
      searchApi
        .suggest(input, controller.signal)
        .then((result) => {
          setSuggestions(result.items);
          setActive(-1);
        })
        .catch(() => undefined);
    }, 150);
    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [text]);

  const visible = open && text.trim().length >= 2 && suggestions.length > 0;

  const go = (params: Record<string, string>) => {
    const kept = Object.fromEntries(KEPT_ON_NEW_SEARCH.filter((key) => current?.[key]).map((key) => [key, current![key]]));
    const search = new URLSearchParams({ ...kept, ...params });
    setOpen(false);
    router.push(search.size ? `/vehicles?${search}` : "/vehicles");
  };

  const choose = (suggestion: Suggestion) =>
    go(suggestion.model ? { brand: suggestion.brand, model: suggestion.model } : { brand: suggestion.brand });

  const read = async (words: string) => {
    setOpen(false);
    setReading(true);
    try {
      const understood = await searchApi.understand(words);
      if (Object.keys(understood.filters).length > 0) {
        const next = new URLSearchParams(understood.queryString);
        // Where the visitor was searching still applies, unless the sentence names a place.
        if (!next.has("near")) {
          for (const key of KEPT_ON_NEW_SEARCH) if (current?.[key] && !next.has(key)) next.set(key, current[key]);
        }
        next.set("asked", words);
        if (understood.source === "AI") next.set("read", "ai");
        router.push(`/vehicles?${next}`);
        return;
      }
    } catch {
      // Reading is a nicety: search the words as they are.
    } finally {
      setReading(false);
    }
    go({ q: words });
  };

  const submit = () => {
    if (active >= 0 && visible) return choose(suggestions[active]);
    const words = text.trim();
    return words ? read(words) : go({});
  };

  const onKeyDown = (event: KeyboardEvent<HTMLInputElement>) => {
    if (event.key === "ArrowDown" && suggestions.length) {
      event.preventDefault();
      setOpen(true);
      setActive((index) => (index + 1) % suggestions.length);
    } else if (event.key === "ArrowUp" && suggestions.length) {
      event.preventDefault();
      setActive((index) => (index <= 0 ? suggestions.length - 1 : index - 1));
    } else if (event.key === "Escape") {
      setOpen(false);
    }
  };

  return (
    <form
      role="search"
      className="relative flex w-full flex-col gap-2 sm:flex-row sm:gap-0"
      onSubmit={(event) => {
        event.preventDefault();
        submit();
      }}
    >
      <div className="relative flex-1">
        <SearchIcon className="pointer-events-none absolute top-1/2 left-3 size-5 -translate-y-1/2 text-muted-foreground" />
        <Input
          role="combobox"
          aria-label="Search vehicles"
          aria-expanded={visible}
          aria-controls={listId}
          aria-autocomplete="list"
          aria-activedescendant={visible && active >= 0 ? `${listId}-${active}` : undefined}
          autoComplete="off"
          autoFocus={autoFocus}
          name="q"
          value={text}
          placeholder={"Try “Toyota Aqua” or “family SUV under 8 million near Kandy”"}
          onChange={(event) => {
            setText(event.target.value);
            setOpen(true);
          }}
          onFocus={() => setOpen(true)}
          onBlur={() => setOpen(false)}
          onKeyDown={onKeyDown}
          className={cn("pl-10", size === "lg" && "h-14 text-base")}
        />
        {visible && (
          <ul
            id={listId}
            role="listbox"
            aria-label="Suggestions"
            className="absolute top-full right-0 left-0 z-30 mt-1 overflow-hidden rounded-lg border bg-popover py-1 text-left text-popover-foreground shadow-overlay"
          >
            {suggestions.map((suggestion, index) => (
              <li
                key={`${suggestion.brand}-${suggestion.model ?? ""}`}
                id={`${listId}-${index}`}
                role="option"
                aria-selected={index === active}
                // Keep focus in the input so the click lands before the list closes.
                onMouseDown={(event) => event.preventDefault()}
                onClick={() => choose(suggestion)}
                onMouseEnter={() => setActive(index)}
                className={cn(
                  "flex cursor-pointer items-center justify-between gap-3 px-3 py-2 text-sm",
                  index === active && "bg-foreground/[0.07]",
                )}
              >
                <span>
                  {suggestion.label}
                  {!suggestion.model && <span className="text-muted-foreground"> · all models</span>}
                </span>
                <span className="text-xs text-muted-foreground">{suggestion.count.toLocaleString("en")}</span>
              </li>
            ))}
          </ul>
        )}
      </div>
      <Button type="submit" size={size === "lg" ? "lg" : "default"} disabled={reading} className={cn(size === "lg" && "h-14 px-8")}>
        {reading ? "Reading..." : "Search"}
      </Button>
    </form>
  );
}
