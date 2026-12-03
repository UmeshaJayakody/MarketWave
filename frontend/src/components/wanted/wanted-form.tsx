"use client";

import { useQueryClient } from "@tanstack/react-query";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { toast } from "sonner";
import { AssistantLogo } from "@/components/assistant/assistant-logo";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Chip, ChipRemove } from "@/components/ui/chip";
import { describedBy, FormField } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage, isApiError } from "@/lib/api/problem";
import { describeQuery } from "@/lib/search/params";
import { searchApi } from "@/lib/search/api";
import type { Understanding } from "@/lib/search/types";
import { wantedApi } from "@/lib/wanted/api";
import { wantedKeys } from "@/lib/wanted/hooks";

type Field = "sentence" | "budget" | "yearMin" | "title" | "description";
type Errors = Partial<Record<Field | "form" | "formCode", string>>;

/** Fields in the order they appear, so the first one with a problem gets the focus. */
const FIELD_IDS: Record<Field, string> = {
  sentence: "wanted-sentence",
  budget: "wanted-budget",
  yearMin: "wanted-year",
  title: "wanted-title",
  description: "wanted-description",
};

/** Where the service's refusals belong on the form. */
const CODE_FIELDS: Record<string, Field> = {
  INVALID_TITLE: "title",
  INVALID_DESCRIPTION: "description",
  WANTED_REQUEST_EMPTY: "sentence",
};

/** Refusals that the form can't fix, and where to go to fix them. */
const CODE_ACTIONS: Record<string, { href: string; label: string }> = {
  WANTED_REQUEST_LIMIT: { href: "/account/wanted", label: "Your requests" },
  EMAIL_NOT_VERIFIED: { href: "/account", label: "Confirm your email" },
};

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
  const [errors, setErrors] = useState<Errors>({});

  const formAction = errors.formCode ? CODE_ACTIONS[errors.formCode] : undefined;
  const all: Record<string, string> = { ...filters, ...(budget ? { priceMax: budget } : {}), ...(yearMin ? { yearMin } : {}) };
  const clear = (field: Field) => setErrors((current) => (current[field] ? { ...current, [field]: undefined } : current));

  const read = async () => {
    if (!sentence.trim()) return;
    setReading(true);
    clear("sentence");
    try {
      const result = await searchApi.understand(sentence.trim());
      setFilters(result.filters);
      setUnderstood(result.understood);
      if (result.filters.priceMax) setBudget(result.filters.priceMax);
      if (result.filters.yearMin) setYearMin(result.filters.yearMin);
      if (!title) setTitle(sentence.trim().slice(0, 120));
      if (Object.keys(result.filters).length === 0) {
        setErrors((current) => ({ ...current, sentence: "Nothing to match on there yet: try a make, a type, a budget or a year." }));
      }
    } catch (error) {
      setErrors((current) => ({ ...current, sentence: errorMessage(error) }));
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

  const check = (): Errors => {
    const found: Errors = {};
    if (Object.keys(all).length === 0) {
      found.sentence = sentence.trim()
        ? "Choose “Fill in” to turn this into something we can match, or set a budget or year."
        : "Say something about the vehicle: a make, a type, a budget or a year.";
    }
    if (budget && !(Number.isInteger(Number(budget)) && Number(budget) > 0)) found.budget = "Enter the budget in rupees, like 6500000.";
    const latest = new Date().getFullYear() + 1;
    if (yearMin && !(Number.isInteger(Number(yearMin)) && Number(yearMin) >= 1950 && Number(yearMin) <= latest)) {
      found.yearMin = `Enter a year from 1950 to ${latest}.`;
    }
    if (!title.trim()) found.title = "Give your request a title.";
    return found;
  };

  const show = (found: Errors) => {
    setErrors(found);
    const first = (Object.keys(FIELD_IDS) as Field[]).find((field) => found[field]);
    if (first) document.getElementById(FIELD_IDS[first])?.focus();
  };

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    const found = check();
    if (Object.keys(found).length > 0) {
      show(found);
      return;
    }
    setBusy(true);
    setErrors({});
    try {
      const created = await wantedApi.post(title.trim(), description.trim(), all);
      void queryClient.invalidateQueries({ queryKey: wantedKeys.all });
      toast.success("Your request is up. We'll tell you when a vehicle fits.");
      router.push(`/wanted/${created.id}`);
    } catch (error) {
      setBusy(false);
      if (!isApiError(error)) return show({ form: errorMessage(error) });
      const field = CODE_FIELDS[error.code];
      const fieldErrors = error.fieldErrors;
      if (field) return show({ [field]: error.message });
      if (fieldErrors.title || fieldErrors.description) return show({ title: fieldErrors.title, description: fieldErrors.description });
      show({ form: errorMessage(error), formCode: error.code });
    }
  };

  return (
    <form method="post" onSubmit={submit} noValidate className="flex flex-col gap-6">
      <Card className="gap-4">
        <FormField id="wanted-sentence" label="What are you looking for?" error={errors.sentence}
          hint="For example: hybrid hatchback under 7 million near Kandy, 2016 or newer">
          <div className="flex gap-2">
            <Input {...describedBy("wanted-sentence", errors.sentence)} value={sentence} maxLength={200}
              onChange={(event) => {
                setSentence(event.target.value);
                clear("sentence");
              }}
              onKeyDown={(event) => {
                if (event.key === "Enter") {
                  event.preventDefault();
                  void read();
                }
              }} />
            <Button variant="secondary" onClick={read} disabled={reading || !sentence.trim()} aria-busy={reading || undefined}
              className="shrink-0">
              <AssistantLogo size={18} thinking={reading} /> Fill in
            </Button>
          </div>
        </FormField>
        {understood.length > 0 && (
          <ul aria-label="Understood" className="flex flex-wrap gap-2">
            {understood.filter((item) => !item.keys.every((key) => key === "priceMax" || key === "yearMin")).map((item) => (
              <li key={item.keys.join()}>
                <Chip variant="filter" asChild>
                  <button type="button" onClick={() => remove(item.keys)} aria-label={`Remove: ${item.label}`}>
                    {item.label} <ChipRemove />
                  </button>
                </Chip>
              </li>
            ))}
          </ul>
        )}
        <div className="grid gap-4 sm:grid-cols-2">
          <FormField id="wanted-budget" label="Budget (LKR, optional)" error={errors.budget}>
            <Input {...describedBy("wanted-budget", errors.budget)} type="number" min={1} inputMode="numeric" value={budget}
              onChange={(event) => {
                setBudget(event.target.value);
                clear("budget");
                clear("sentence");
              }} />
          </FormField>
          <FormField id="wanted-year" label="Year from (optional)" error={errors.yearMin}>
            <Input {...describedBy("wanted-year", errors.yearMin)} type="number" min={1950} inputMode="numeric" value={yearMin}
              onChange={(event) => {
                setYearMin(event.target.value);
                clear("yearMin");
                clear("sentence");
              }} />
          </FormField>
        </div>
        <p className="text-sm text-muted-foreground">Matches: {describeQuery(new URLSearchParams(all).toString())}</p>
      </Card>

      <Card className="gap-4">
        <FormField id="wanted-title" label="Title" error={errors.title}>
          <Input {...describedBy("wanted-title", errors.title)} maxLength={120} value={title} aria-required
            onChange={(event) => {
              setTitle(event.target.value);
              clear("title");
            }} />
        </FormField>
        <FormField id="wanted-description" label="Anything else sellers should know? (optional)" error={errors.description}>
          <Textarea {...describedBy("wanted-description", errors.description)} rows={4} maxLength={1000} value={description}
            placeholder="Colour, number of owners, when you want to buy..."
            onChange={(event) => {
              setDescription(event.target.value);
              clear("description");
            }} />
        </FormField>
      </Card>

      {errors.form && (
        <Alert variant="error">
          {errors.form}
          {formAction && (
            <> <Link href={formAction.href} className="font-medium text-primary hover:underline">{formAction.label}</Link></>
          )}
        </Alert>
      )}
      <Button type="submit" size="lg" pending={busy}>Post wanted request</Button>
    </form>
  );
}
