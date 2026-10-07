"use client";

import { useState, type ReactNode } from "react";
import { Button } from "./button";
import { Chip, ChipGroup } from "./chip";
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogTrigger } from "./dialog";
import { FormField } from "./form-field";
import { Textarea } from "./textarea";

/** Asks why, before something is turned down or ended (a moderation decision, a pre-order removed); the other side sees it. */
export function ReasonDialog({
  trigger,
  title,
  description,
  presets,
  confirmLabel,
  optional = false,
  maxLength = 500,
  onConfirm,
}: {
  trigger: ReactNode;
  title: string;
  description: string;
  presets: string[];
  confirmLabel: string;
  /** The reason can be left out. */
  optional?: boolean;
  maxLength?: number;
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
        <FormField id="reason-dialog-reason" label={optional ? "Reason (optional)" : "Reason"}>
          <Textarea id="reason-dialog-reason" rows={3} maxLength={maxLength} value={reason} onChange={(event) => setReason(event.target.value)} />
        </FormField>
        <Button variant="destructive" onClick={confirm} pending={busy} disabled={!optional && reason.trim() === ""}>
          {confirmLabel}
        </Button>
      </DialogContent>
    </Dialog>
  );
}
