"use client";

import { useState, type ReactNode } from "react";
import { Button } from "@/components/ui/button";
import { Chip, ChipGroup } from "@/components/ui/chip";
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
        <ChipGroup label="Common reasons">
          {presets.map((preset) => (
            <Chip key={preset} variant="choice" asChild>
              <button type="button" aria-pressed={reason === preset} onClick={() => setReason(preset)}>{preset}</button>
            </Chip>
          ))}
        </ChipGroup>
        <FormField id="moderation-reason" label="Reason">
          <Textarea id="moderation-reason" rows={3} maxLength={500} value={reason} onChange={(event) => setReason(event.target.value)} />
        </FormField>
        <Button variant="destructive" onClick={confirm} pending={busy} disabled={reason.trim() === ""}>
          {confirmLabel}
        </Button>
      </DialogContent>
    </Dialog>
  );
}
