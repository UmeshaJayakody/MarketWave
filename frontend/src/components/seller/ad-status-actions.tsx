"use client";

import { CheckCircle2Icon, PauseIcon, PencilIcon, PlayIcon, SendIcon, Trash2Icon, Undo2Icon } from "lucide-react";
import Link from "next/link";
import { useState } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { errorMessage } from "@/lib/api/problem";
import { refreshAdPages } from "@/lib/listings/actions";
import { listingsApi } from "@/lib/listings/api";
import { can } from "@/lib/listings/status";
import type { OwnerAd } from "@/lib/listings/types";

/**
 * The lifecycle buttons that make sense for the ad's current state. After any change the
 * cached public pages for this ad are refreshed, so buyers see it on their next request.
 */
export function AdStatusActions({
  ad,
  onChange,
  showEdit = true,
}: {
  ad: OwnerAd;
  /** The updated ad, or null once deleted. */
  onChange: (ad: OwnerAd | null) => void;
  showEdit?: boolean;
}) {
  const [busy, setBusy] = useState(false);

  const run = async (action: () => Promise<OwnerAd | null>, success: string) => {
    setBusy(true);
    try {
      const updated = await action();
      void refreshAdPages(ad.slug).catch(() => undefined);
      onChange(updated);
      toast.success(success);
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };

  const submitMessage = (updated: OwnerAd) =>
    updated.status === "REJECTED" ? "Our automatic checks found a problem. See the details on the ad." : "Submitted for review";

  return (
    <div className="flex flex-wrap gap-2">
      {showEdit && can(ad.status, "edit") && (
        <Button variant="outline" size="sm" asChild>
          <Link href={`/seller/ads/${ad.id}`}>
            <PencilIcon /> Edit
          </Link>
        </Button>
      )}
      {can(ad.status, "submit") && (
        <Button
          size="sm"
          // Waiting for a paid slot: asking again only helps once free ads reset on the 1st.
          variant={ad.status === "PAYMENT_REQUIRED" ? "outline" : "default"}
          disabled={busy}
          onClick={async () => {
            setBusy(true);
            try {
              const updated = await listingsApi.submit(ad.id);
              onChange(updated);
              if (updated.status === "REJECTED") toast.error(submitMessage(updated));
              else toast.success(submitMessage(updated));
            } catch (error) {
              toast.error(errorMessage(error));
            } finally {
              setBusy(false);
            }
          }}
        >
          <SendIcon /> {ad.status === "EXPIRED" ? "Renew" : ad.status === "PAYMENT_REQUIRED" ? "Try again" : "Submit for review"}
        </Button>
      )}
      {can(ad.status, "withdraw") && (
        <Button variant="outline" size="sm" disabled={busy} onClick={() => run(() => listingsApi.withdraw(ad.id), "Moved back to drafts")}>
          <Undo2Icon /> Back to draft
        </Button>
      )}
      {can(ad.status, "pause") && (
        <Button variant="outline" size="sm" disabled={busy} onClick={() => run(() => listingsApi.pause(ad.id), "Ad paused")}>
          <PauseIcon /> Pause
        </Button>
      )}
      {can(ad.status, "reactivate") && (
        <Button variant="outline" size="sm" disabled={busy} onClick={() => run(() => listingsApi.reactivate(ad.id), "Ad is live again")}>
          <PlayIcon /> Reactivate
        </Button>
      )}
      {can(ad.status, "markSold") && (
        <ConfirmDialog
          trigger={<Button variant="outline" size="sm" disabled={busy}><CheckCircle2Icon /> Mark as sold</Button>}
          title="Mark this vehicle as sold?"
          description="Buyers will see a sold badge and can no longer contact you through this ad. This can't be undone."
          confirmLabel="Mark as sold"
          onConfirm={() => run(() => listingsApi.markSold(ad.id), "Congratulations on the sale!")}
        />
      )}
      {can(ad.status, "remove") && (
        <ConfirmDialog
          trigger={<Button variant="ghost" size="sm" disabled={busy} className="text-destructive"><Trash2Icon /> Delete</Button>}
          title="Delete this ad?"
          description="The ad comes down for everyone and can't be restored."
          confirmLabel="Delete ad"
          destructive
          onConfirm={() => run(async () => {
            await listingsApi.remove(ad.id);
            return null;
          }, "Ad deleted")}
        />
      )}
    </div>
  );
}
