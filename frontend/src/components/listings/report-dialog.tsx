"use client";

import { FlagIcon } from "lucide-react";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { toast } from "sonner";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { FormField } from "@/components/ui/form-field";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage } from "@/lib/api/problem";
import { loginUrl } from "@/lib/auth/redirect";
import { useAuthStore } from "@/lib/auth/store";
import { listingsApi } from "@/lib/listings/api";
import { cn } from "@/lib/utils";

const REASONS = [
  { value: "SCAM", label: "Looks like a scam" },
  { value: "WRONG_DETAILS", label: "Wrong or misleading details" },
  { value: "ALREADY_SOLD", label: "Already sold" },
  { value: "DUPLICATE", label: "Duplicate ad" },
  { value: "OFFENSIVE", label: "Offensive content" },
  { value: "OTHER", label: "Something else" },
];

export function ReportDialog({ adId }: { adId: string }) {
  const router = useRouter();
  const authenticated = useAuthStore((state) => state.status === "authenticated");
  const [open, setOpen] = useState(false);
  const [reason, setReason] = useState<string | null>(null);
  const [details, setDetails] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [sending, setSending] = useState(false);

  const send = async () => {
    if (!reason) return;
    setSending(true);
    setError(null);
    try {
      await listingsApi.report(adId, reason, details.trim() || undefined);
      toast.success("Thanks. Our moderators will take a look.");
      setOpen(false);
      setReason(null);
      setDetails("");
    } catch (failure) {
      setError(errorMessage(failure));
    } finally {
      setSending(false);
    }
  };

  return (
    <Dialog
      open={open}
      onOpenChange={(next) => {
        if (next && !authenticated) {
          router.push(loginUrl(window.location.pathname + window.location.search));
          return;
        }
        setOpen(next);
      }}
    >
      <DialogTrigger asChild>
        <Button variant="ghost" size="sm" className="text-muted-foreground">
          <FlagIcon /> Report this ad
        </Button>
      </DialogTrigger>
      <DialogContent>
        <DialogTitle>Report this ad</DialogTitle>
        <DialogDescription>Reports are anonymous to the seller.</DialogDescription>
        {error && <Alert variant="error">{error}</Alert>}
        <fieldset className="grid gap-2">
          <legend className="sr-only">Reason</legend>
          {REASONS.map((option) => (
            <label
              key={option.value}
              className={cn(
                "flex cursor-pointer items-center gap-3 rounded-md border px-3 py-2 text-sm transition",
                reason === option.value ? "border-primary bg-primary/5" : "hover:bg-muted",
              )}
            >
              <input
                type="radio"
                name="reason"
                value={option.value}
                checked={reason === option.value}
                onChange={() => setReason(option.value)}
                className="accent-primary"
              />
              {option.label}
            </label>
          ))}
        </fieldset>
        <FormField id="report-details" label="Details (optional)">
          <Textarea id="report-details" maxLength={1000} rows={3} value={details} onChange={(event) => setDetails(event.target.value)} />
        </FormField>
        <Button onClick={send} disabled={!reason || sending}>
          {sending ? "Sending..." : "Send report"}
        </Button>
      </DialogContent>
    </Dialog>
  );
}
