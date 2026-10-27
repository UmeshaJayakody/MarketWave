"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { CheckIcon, Loader2Icon, XIcon } from "lucide-react";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { toast } from "sonner";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { describedBy, FormField } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { OptionCard } from "@/components/ui/option-card";
import { QueryState } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage, isApiError } from "@/lib/api/problem";
import { useAuthStore } from "@/lib/auth/store";
import { siteApi, storesApi } from "@/lib/sites/api";
import type { HandleCheck } from "@/lib/sites/types";
import { cn } from "@/lib/utils";
import { TemplateSwatch } from "./template-swatch";

const ROOT_DOMAIN = process.env.NEXT_PUBLIC_ROOT_DOMAIN ?? "localhost:3000";
/** site-service's default, and first in its list. */
const DEFAULT_TEMPLATE = "marketwave";

type Field = "name" | "handle" | "phone";
const FIELD_IDS: Record<Field, string> = { name: "store-name", handle: "store-handle", phone: "store-phone" };

/** "Lanka Auto Traders (Pvt) Ltd" -> "lanka-auto-traders" */
export function handleFrom(name: string): string {
  return name.toLowerCase().normalize("NFD").replace(/\p{M}/gu, "").replace(/\b(pvt|ltd|private|limited)\b/g, "")
    .replace(/[^a-z0-9]+/g, "-").replace(/^-+|-+$/g, "").replace(/-{2,}/g, "-").slice(0, 40).replace(/-+$/, "");
}

/** Opening a store: name, web address (checked as you type), contact and a starter design. */
export function OpenStoreForm() {
  const router = useRouter();
  const queryClient = useQueryClient();
  const user = useAuthStore((state) => state.user);
  const [name, setName] = useState("");
  const [handle, setHandle] = useState("");
  const [handleEdited, setHandleEdited] = useState(false);
  const [city, setCity] = useState(user?.city ?? "");
  const [phone, setPhone] = useState(user?.phone ?? "");
  const [templateId, setTemplateId] = useState(DEFAULT_TEMPLATE);
  const [check, setCheck] = useState<HandleCheck | null>(null);
  const [errors, setErrors] = useState<Partial<Record<Field, string>>>({});
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const templates = useQuery({ queryKey: ["templates"], queryFn: siteApi.templates, staleTime: Infinity });
  const effectiveHandle = handleEdited ? handle : handleFrom(name);

  useEffect(() => {
    if (effectiveHandle.length < 3) return;
    const controller = new AbortController();
    const timer = setTimeout(() => {
      storesApi.checkHandle(effectiveHandle).then(setCheck).catch(() => undefined);
    }, 300);
    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [effectiveHandle]);

  const current = check?.handle === effectiveHandle ? check : null;
  const clear = (field: Field) => setErrors((all) => (all[field] ? { ...all, [field]: undefined } : all));

  const show = (found: Partial<Record<Field, string>>) => {
    setErrors(found);
    const first = (Object.keys(FIELD_IDS) as Field[]).find((field) => found[field]);
    if (first) document.getElementById(FIELD_IDS[first])?.focus();
  };

  const submit = async (event: React.FormEvent) => {
    event.preventDefault();
    setError(null);
    const found: Partial<Record<Field, string>> = {};
    if (!name.trim()) found.name = "Give your store a name.";
    if (effectiveHandle.length < 3) found.handle = "Use at least 3 letters or digits.";
    else if (current && !current.available) found.handle = current.reason ?? "That address is taken.";
    if (!phone.trim()) found.phone = "Add a phone number buyers can call.";
    if (Object.keys(found).length > 0) return show(found);

    setSubmitting(true);
    try {
      const created = await storesApi.create({ name: name.trim(), handle: effectiveHandle, city: city.trim() || undefined, phone: phone.trim(), templateId });
      await queryClient.invalidateQueries({ queryKey: ["stores", "mine"] });
      toast.success("Your store is open. Now make the website yours.");
      router.push(`/editor/${created.store.id}`);
    } catch (failure) {
      setSubmitting(false);
      const field = isApiError(failure) ? failure.problem.field : undefined;
      if (field === "handle" || field === "phone" || field === "name") return show({ [field]: errorMessage(failure) });
      setError(isApiError(failure) && failure.code === "EMAIL_NOT_VERIFIED"
        ? "Confirm your email address first: we sent you a link when you signed up."
        : errorMessage(failure));
    }
  };

  return (
    <form method="post" onSubmit={submit} className="flex flex-col gap-6" noValidate>
      {error && <Alert variant="error">{error}</Alert>}
      <Card className="gap-5">
        <FormField id="store-name" label="Store name" error={errors.name}>
          <Input {...describedBy("store-name", errors.name)} maxLength={80} value={name} aria-required placeholder="Lanka Auto Traders"
            onChange={(event) => {
              setName(event.target.value);
              clear("name");
              if (!handleEdited) clear("handle");
            }} />
        </FormField>
        <FormField id="store-handle" label="Web address" error={errors.handle}>
          {/* The address and its domain read as one field, outlined together when focused. */}
          <div className="flex items-center border border-input bg-card focus-within:border-ring has-[[aria-invalid]]:border-destructive has-focus-visible:outline-2 has-focus-visible:outline-offset-2 has-focus-visible:outline-ring">
            <Input id="store-handle" maxLength={40} value={effectiveHandle} aria-required aria-invalid={errors.handle ? true : undefined}
              aria-describedby={errors.handle ? "store-handle-error" : "store-handle-status"}
              onChange={(event) => {
                setHandleEdited(true);
                setHandle(event.target.value.toLowerCase().replace(/[^a-z0-9-]/g, ""));
                clear("handle");
              }}
              className="border-0 focus-visible:outline-none" />
            <span className="shrink-0 pr-3 text-sm text-muted-foreground">.{ROOT_DOMAIN.replace(/:\d+$/, "")}</span>
          </div>
          {!errors.handle && (
            <p id="store-handle-status" aria-live="polite"
              className={cn("flex items-center gap-1 text-xs", current?.available ? "text-success" : current ? "text-destructive" : "text-muted-foreground")}>
              {effectiveHandle.length < 3 && "Letters, digits and dashes"}
              {effectiveHandle.length >= 3 && !current && <><Loader2Icon className="size-3 animate-spin" /> Checking...</>}
              {current?.available && <><CheckIcon className="size-3.5" /> Available</>}
              {current && !current.available && <><XIcon className="size-3.5" /> {current.reason}</>}
            </p>
          )}
        </FormField>
        <div className="grid gap-4 sm:grid-cols-2">
          <FormField id="store-city" label="City">
            <Input id="store-city" maxLength={100} value={city} onChange={(event) => setCity(event.target.value)} />
          </FormField>
          <FormField id="store-phone" label="Phone buyers can call" error={errors.phone}>
            <Input {...describedBy("store-phone", errors.phone)} type="tel" autoComplete="tel" maxLength={30} value={phone} aria-required
              onChange={(event) => {
                setPhone(event.target.value);
                clear("phone");
              }} />
          </FormField>
        </div>
      </Card>

      <fieldset className="flex flex-col gap-3">
        <legend className="heading mb-1">Pick a starting design</legend>
        <p className="text-sm text-muted-foreground">You can change everything afterwards in the editor.</p>
        <QueryState query={templates}
          loading={<div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">{[0, 1, 2].map((i) => <Skeleton key={i} className="h-52" />)}</div>}>
          {(list) => (
            <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
              {list.map((template) => (
                <OptionCard key={template.id} name="template" value={template.id} checked={templateId === template.id}
                  onChange={() => setTemplateId(template.id)} media={<TemplateSwatch template={template} />}
                  label={template.name} description={template.description} />
              ))}
            </div>
          )}
        </QueryState>
      </fieldset>

      <Button type="submit" size="lg" pending={submitting} className="self-start">Open my store</Button>
    </form>
  );
}
