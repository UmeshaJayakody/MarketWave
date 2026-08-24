"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { CheckIcon, Loader2Icon, XIcon } from "lucide-react";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { toast } from "sonner";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { FormField } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { errorMessage, isApiError } from "@/lib/api/problem";
import { useAuthStore } from "@/lib/auth/store";
import { siteApi, storesApi } from "@/lib/sites/api";
import type { HandleCheck } from "@/lib/sites/types";
import { cn } from "@/lib/utils";

const ROOT_DOMAIN = process.env.NEXT_PUBLIC_ROOT_DOMAIN ?? "localhost:3000";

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
  const [templateId, setTemplateId] = useState("showroom");
  const [check, setCheck] = useState<HandleCheck | null>(null);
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

  const submit = async (event: React.FormEvent) => {
    event.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      const created = await storesApi.create({ name: name.trim(), handle: effectiveHandle, city: city.trim() || undefined, phone: phone.trim(), templateId });
      await queryClient.invalidateQueries({ queryKey: ["stores", "mine"] });
      toast.success("Your store is open. Now make the website yours.");
      router.push(`/editor/${created.store.id}`);
    } catch (failure) {
      setError(isApiError(failure) && failure.code === "EMAIL_NOT_VERIFIED"
        ? "Confirm your email address first: we sent you a link when you signed up."
        : errorMessage(failure));
      setSubmitting(false);
    }
  };

  return (
    <form onSubmit={submit} className="flex flex-col gap-6" noValidate>
      {error && <Alert variant="error">{error}</Alert>}
      <Card className="gap-5">
        <FormField id="store-name" label="Store name">
          <Input id="store-name" required maxLength={80} value={name} onChange={(event) => setName(event.target.value)} placeholder="Lanka Auto Traders" />
        </FormField>
        <FormField id="store-handle" label="Web address" hint={current ? undefined : "Letters, digits and dashes"}>
          <div className="flex items-center rounded-md border bg-card focus-within:ring-[3px] focus-within:ring-ring/50">
            <Input id="store-handle" required maxLength={40} value={effectiveHandle} aria-describedby="store-handle-status"
              onChange={(event) => { setHandleEdited(true); setHandle(event.target.value.toLowerCase().replace(/[^a-z0-9-]/g, "")); }}
              className="border-0 shadow-none focus-visible:ring-0" />
            <span className="shrink-0 pr-3 text-sm text-muted-foreground">.{ROOT_DOMAIN.replace(/:\d+$/, "")}</span>
          </div>
          <p id="store-handle-status" className={cn("flex items-center gap-1 text-xs", current?.available ? "text-success" : "text-destructive")} aria-live="polite">
            {effectiveHandle.length >= 3 && !current && <><Loader2Icon className="size-3 animate-spin text-muted-foreground" /> <span className="text-muted-foreground">Checking...</span></>}
            {current?.available && <><CheckIcon className="size-3.5" /> Available</>}
            {current && !current.available && <><XIcon className="size-3.5" /> {current.reason}</>}
          </p>
        </FormField>
        <div className="grid gap-4 sm:grid-cols-2">
          <FormField id="store-city" label="City">
            <Input id="store-city" maxLength={100} value={city} onChange={(event) => setCity(event.target.value)} />
          </FormField>
          <FormField id="store-phone" label="Phone buyers can call">
            <Input id="store-phone" type="tel" required maxLength={30} value={phone} onChange={(event) => setPhone(event.target.value)} />
          </FormField>
        </div>
      </Card>

      <fieldset className="flex flex-col gap-3">
        <legend className="mb-3 text-2xl font-bold tracking-[-0.03em]">Pick a starting design</legend>
        <p className="-mt-2 text-sm text-muted-foreground">You can change everything afterwards in the editor.</p>
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          {templates.data?.map((template) => (
            <label key={template.id}
              className={cn("flex cursor-pointer flex-col gap-2 rounded-xl border p-3 transition has-[:checked]:border-primary has-[:checked]:ring-2 has-[:checked]:ring-primary/30")}>
              <input type="radio" name="template" value={template.id} checked={templateId === template.id} onChange={() => setTemplateId(template.id)} className="sr-only" />
              <span className="flex h-20 overflow-hidden rounded-md" style={{ background: template.mode === "dark" ? "#0b0f17" : "#f1f5f9" }}>
                <span className="m-2 w-2/3 rounded" style={{ background: template.primary }} />
                <span className="my-2 mr-2 w-1/3 rounded" style={{ background: template.accent }} />
              </span>
              <span className="font-medium">{template.name}</span>
              <span className="text-xs text-muted-foreground">{template.description}</span>
            </label>
          ))}
        </div>
      </fieldset>

      <Button type="submit" size="lg" disabled={submitting || !name.trim() || !phone.trim() || current?.available !== true} className="self-start">
        {submitting ? "Opening your store..." : "Open my store"}
      </Button>
    </form>
  );
}
