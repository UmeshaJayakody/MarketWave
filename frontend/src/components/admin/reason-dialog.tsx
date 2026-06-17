"use client";

import { useState, type ReactNode } from "react";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { FormField } from "@/components/ui/form-field";
import { Textarea } from "@/components/ui/textarea";

/** Asks for the reason behind a moderation decision; the seller sees it. */
export function ReasonDialog({
  trigger,
  title,
  description,
  presets,
  confirmLabel,
  onConfirm,
}: {
  trigger: ReactNode;
  title: string;
  description: string;
  presets: string[];
  confirmLabel: string;
  onConfirm: (reason: string) => Promise<void>;
}) {
  const [open, setOpen] = useState(false);
  const [reason, setReason] = useState("");
  const [busy, setBusy] = useState(false);

  const confirm = async () => {
    setBusy(true);
    try {
      await onConfirm(reason.trim());
      setOpen(false);
      setReason("");
    } finally {
      setBusy(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild>{trigger}</DialogTrigger>
      <DialogContent>
        <DialogTitle>{title}</DialogTitle>
        <DialogDescription>{description}</DialogDescription>
        <div className="flex flex-wrap gap-2">
          {presets.map((preset) => (
            <button key={preset} type="button" onClick={() => setReason(preset)} className="rounded-full border px-3 py-1 text-xs hover:bg-muted">
              {preset}
            </button>
          ))}
        </div>
        <FormField id="moderation-reason" label="Reason">
          <Textarea id="moderation-reason" rows={3} maxLength={500} value={reason} onChange={(event) => setReason(event.target.value)} />
        </FormField>
        <Button variant="destructive" onClick={confirm} disabled={busy || reason.trim() === ""}>
          {busy ? "Working..." : confirmLabel}
        </Button>
      </DialogContent>
    </Dialog>
  );
}
