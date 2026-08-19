"use client";

import { useQueryClient } from "@tanstack/react-query";
import { SparklesIcon, XIcon } from "lucide-react";
import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { FormField } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage } from "@/lib/api/problem";
import { describeQuery } from "@/lib/search/params";
import { searchApi } from "@/lib/search/api";
import type { Understanding } from "@/lib/search/types";
import { wantedApi } from "@/lib/wanted/api";
import { wantedKeys } from "@/lib/wanted/hooks";

/**
 * A wanted request. The buyer describes the vehicle in a sentence, which search-service reads
 * into filters (shown as removable chips); budget and year can be set directly. New ads that
 * fit the filters are matched to the request as they are listed.
 */
export function WantedForm() {
  const router = useRouter();
  const queryClient = useQueryClient();
  const [sentence, setSentence] = useState("");
  const [understood, setUnderstood] = useState<Understanding["understood"]>([]);
  const [filters, setFilters] = useState<Record<string, string>>({});
  const [title, setTitle] = useState("");
  const [description, setDescription] = useState("");
  const [budget, setBudget] = useState("");
  const [yearMin, setYearMin] = useState("");
  const [reading, setReading] = useState(false);
  const [busy, setBusy] = useState(false);

  const all: Record<string, string> = { ...filters, ...(budget ? { priceMax: budget } : {}), ...(yearMin ? { yearMin } : {}) };

  const read = async () => {
    if (!sentence.trim()) return;
    setReading(true);
    try {
      const result = await searchApi.understand(sentence.trim());
      setFilters(result.filters);
      setUnderstood(result.understood);
      if (result.filters.priceMax) setBudget(result.filters.priceMax);
      if (result.filters.yearMin) setYearMin(result.filters.yearMin);
      if (!title) setTitle(sentence.trim().slice(0, 120));
      if (Object.keys(result.filters).length === 0) toast.info("Nothing to filter on there yet: try a make, a type, a budget or a year.");
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setReading(false);
    }
  };

  const remove = (keys: string[]) => {
    setFilters((current) => Object.fromEntries(Object.entries(current).filter(([key]) => !keys.includes(key))));
    setUnderstood((current) => current.filter((item) => !item.keys.some((key) => keys.includes(key))));
    if (keys.includes("priceMax")) setBudget("");
    if (keys.includes("yearMin")) setYearMin("");
  };

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setBusy(true);
    try {
      const created = await wantedApi.post(title.trim(), description.trim(), all);
      void queryClient.invalidateQueries({ queryKey: wantedKeys.all });
      toast.success("Your request is up. We'll tell you when a vehicle fits.");
      router.push(`/wanted/${created.id}`);
    } catch (error) {
      toast.error(errorMessage(error));
      setBusy(false);
    }
  };

  return (
    <form onSubmit={submit} className="flex flex-col gap-6">
      <Card className="gap-4">
        <FormField id="wanted-sentence" label="What are you looking for?"
          hint="For example: hybrid hatchback under 7 million near Kandy, 2016 or newer">
          <div className="flex gap-2">
            <Input id="wanted-sentence" value={sentence} maxLength={200} onChange={(event) => setSentence(event.target.value)}
              onKeyDown={(event) => {
                if (event.key === "Enter") {
                  event.preventDefault();
                  void read();
                }
              }} />
            <Button type="button" variant="secondary" onClick={read} disabled={reading || !sentence.trim()} className="shrink-0">
              <SparklesIcon /> {reading ? "Reading..." : "Fill in"}
            </Button>
          </div>
        </FormField>
        {understood.length > 0 && (
          <ul aria-label="Understood" className="flex flex-wrap gap-2">
            {understood.filter((item) => !item.keys.every((key) => key === "priceMax" || key === "yearMin")).map((item) => (
              <li key={item.keys.join()}>
                <button type="button" onClick={() => remove(item.keys)} aria-label={`Remove: ${item.label}`}
                  className="flex items-center gap-1 rounded-pill border bg-card px-3 py-1 text-xs font-medium transition hover:border-destructive/40">
                  {item.label} <XIcon className="size-3.5" />
                </button>
              </li>
            ))}
          </ul>
        )}
        <div className="grid gap-4 sm:grid-cols-2">
          <FormField id="wanted-budget" label="Budget (LKR, optional)">
            <Input id="wanted-budget" type="number" min={1} inputMode="numeric" value={budget} onChange={(event) => setBudget(event.target.value)} />
          </FormField>
          <FormField id="wanted-year" label="Year from (optional)">
            <Input id="wanted-year" type="number" min={1950} max={2100} inputMode="numeric" value={yearMin}
              onChange={(event) => setYearMin(event.target.value)} />
          </FormField>
        </div>
        <p className="text-sm text-muted-foreground">Matches: {describeQuery(new URLSearchParams(all).toString())}</p>
      </Card>

      <Card className="gap-4">
        <FormField id="wanted-title" label="Title">
          <Input id="wanted-title" required maxLength={120} value={title} onChange={(event) => setTitle(event.target.value)} />
        </FormField>
        <FormField id="wanted-description" label="Anything else sellers should know? (optional)">
          <Textarea id="wanted-description" rows={4} maxLength={1000} value={description}
            placeholder="Colour, number of owners, when you want to buy..." onChange={(event) => setDescription(event.target.value)} />
        </FormField>
      </Card>

      <Button type="submit" size="lg" disabled={busy || !title.trim()}>{busy ? "Posting..." : "Post wanted request"}</Button>
    </form>
  );
}
