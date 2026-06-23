"use client";

import { BellPlusIcon } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { toast } from "sonner";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { FormField } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { errorMessage } from "@/lib/api/problem";
import { loginUrl } from "@/lib/auth/redirect";
import { useAuthStore } from "@/lib/auth/store";
import { savedSearchApi } from "@/lib/search/api";

/** Saves the current search; new ads that match it then come as alerts. */
export function SaveSearchButton({ filters, suggestedName }: { filters: Record<string, string>; suggestedName: string }) {
  const router = useRouter();
  const status = useAuthStore((state) => state.status);
  const [open, setOpen] = useState(false);
  const [name, setName] = useState(suggestedName);
  const [alerts, setAlerts] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const save = async () => {
    setSaving(true);
    setError(null);
    try {
      await savedSearchApi.save(name.trim(), filters, alerts);
      setOpen(false);
      toast.success(alerts ? "Search saved. We'll tell you when new matches are posted." : "Search saved.", {
        action: { label: "View", onClick: () => router.push("/account/searches") },
      });
    } catch (failure) {
      setError(errorMessage(failure));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Dialog
      open={open}
      onOpenChange={(next) => {
        if (next && status !== "authenticated") {
          router.push(loginUrl(window.location.pathname + window.location.search));
          return;
        }
        setOpen(next);
      }}
    >
      <DialogTrigger asChild>
        <Button variant="outline" size="sm" disabled={status === "loading"}>
          <BellPlusIcon /> Save search
        </Button>
      </DialogTrigger>
      <DialogContent>
        <DialogTitle>Save this search</DialogTitle>
        <DialogDescription>Run it again any time from your account.</DialogDescription>
        {error && <Alert variant="error">{error}</Alert>}
        <FormField id="saved-search-name" label="Name">
          <Input id="saved-search-name" maxLength={100} value={name} onChange={(event) => setName(event.target.value)} />
        </FormField>
        <label className="flex items-center gap-2 text-sm">
          <input type="checkbox" className="size-4 accent-primary" checked={alerts} onChange={(event) => setAlerts(event.target.checked)} />
          Alert me when a new matching ad is posted
        </label>
        <div className="flex items-center justify-between gap-2">
          <Link href="/account/searches" className="text-sm text-primary hover:underline">My saved searches</Link>
          <Button onClick={save} disabled={saving || !name.trim()}>{saving ? "Saving..." : "Save search"}</Button>
        </div>
      </DialogContent>
    </Dialog>
  );
}
