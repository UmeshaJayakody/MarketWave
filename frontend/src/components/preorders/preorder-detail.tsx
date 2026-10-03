"use client";

import { useQueryClient } from "@tanstack/react-query";
import { ArrowLeftIcon, CalendarCheckIcon, CarFrontIcon, PhoneIcon, SendIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { useParams } from "next/navigation";
import { useState, type FormEvent } from "react";
import { toast } from "sonner";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { EmptyState } from "@/components/ui/empty-state";
import { QueryError } from "@/components/ui/query-state";
import { RelativeTime } from "@/components/ui/relative-time";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage, isApiError } from "@/lib/api/problem";
import { formatPrice } from "@/lib/listings/format";
import { preordersApi } from "@/lib/preorders/api";
import { preorderKeys, usePreorder } from "@/lib/preorders/hooks";
import { isFinalMove, isOpen, moveLabel, PREORDER_STATUS, statusHint } from "@/lib/preorders/status";
import type { Preorder, PreorderDetail as Detail, PreorderStatus } from "@/lib/preorders/types";
import { cn } from "@/lib/utils";

function useApply(id: string) {
  const queryClient = useQueryClient();
  return (detail: Detail) => {
    queryClient.setQueryData(preorderKeys.detail(id), detail);
    void queryClient.invalidateQueries({ queryKey: preorderKeys.all, predicate: (query) => query.queryKey[1] !== "detail" });
  };
}

function Moves({ preorder }: { preorder: Preorder }) {
  const apply = useApply(preorder.id);
  const [busy, setBusy] = useState(false);

  const move = async (next: PreorderStatus) => {
    setBusy(true);
    try {
      apply(await preordersApi.move(preorder.id, next));
      toast.success(`Marked as ${PREORDER_STATUS[next].label.toLowerCase()}`);
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };

  if (preorder.moves.length === 0) return null;
  return (
    <div className="flex flex-wrap gap-2">
      {preorder.moves.map((next) =>
        isFinalMove(next) ? (
          <ConfirmDialog key={next}
            trigger={<Button variant="outline" disabled={busy}>{moveLabel(next)}</Button>}
            title={next === "CANCELLED" ? "Cancel this reservation?" : "Decline this reservation?"}
            description={next === "CANCELLED"
              ? "The seller will be told you no longer want it held."
              : "The buyer will be told you can't hold this vehicle for them."}
            confirmLabel={moveLabel(next)} destructive
            onConfirm={() => move(next)} />
        ) : (
          <Button key={next} variant={next === "ACCEPTED" ? "default" : "secondary"} disabled={busy} onClick={() => move(next)}>
            {moveLabel(next)}
          </Button>
        ),
      )}
    </div>
  );
}

function Notes({ detail }: { detail: Detail }) {
  const apply = useApply(detail.preorder.id);
  const [text, setText] = useState("");
  const [busy, setBusy] = useState(false);
  const open = isOpen(detail.preorder.status);

  const send = async (event: FormEvent) => {
    event.preventDefault();
    if (!text.trim()) return;
    setBusy(true);
    try {
      apply(await preordersApi.post(detail.preorder.id, text.trim()));
      setText("");
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };

  return (
    <section aria-labelledby="notes-heading" className="flex flex-col gap-3">
      <h3 id="notes-heading" className="font-semibold">Notes</h3>
      {detail.messages.length === 0 ? (
        <p className="text-sm text-muted-foreground">
          No notes yet. Use them for details like when to see the vehicle; the other side is told.
        </p>
      ) : (
        <ol aria-label="Notes" className="flex flex-col gap-2">
          {detail.messages.map((note) => (
            <li key={note.id} className={cn("flex flex-col", note.mine ? "items-end" : "items-start")}>
              <span className={cn("max-w-[85%] rounded-2xl px-3.5 py-2 text-sm whitespace-pre-wrap break-words",
                note.mine ? "rounded-br-md bg-primary text-primary-foreground" : "rounded-bl-md bg-muted")}>
                {note.body}
              </span>
              <span className="px-1 pt-0.5 text-xs text-muted-foreground">
                {note.from} · <RelativeTime iso={note.sentAt} />
              </span>
            </li>
          ))}
        </ol>
      )}
      {open ? (
        <form onSubmit={send} className="flex items-end gap-2">
          <Textarea aria-label="Write a note" rows={2} maxLength={2000} value={text}
            onChange={(event) => setText(event.target.value)} />
          <Button type="submit" disabled={busy || !text.trim()} className="shrink-0"><SendIcon /> Send</Button>
        </form>
      ) : (
        <p className="text-sm text-muted-foreground">This reservation is closed.</p>
      )}
    </section>
  );
}

/** One reservation, from either side: the vehicle, the buyer's request, where it stands, and the notes. */
export function PreorderDetail() {
  const { id } = useParams<{ id: string }>();
  const query = usePreorder(id);
  const { data, error } = query;

  if (isApiError(error) && (error.status === 404 || error.status === 403)) {
    return (
      <EmptyState icon={<CalendarCheckIcon />} title="This reservation isn't here"
        action={<Button asChild variant="outline"><Link href="/account/preorders">My reservations</Link></Button>}>
        The link may be wrong, or the reservation belongs to another account.
      </EmptyState>
    );
  }
  if (error) return <QueryError error={error} retry={() => void query.refetch()} retrying={query.isFetching} />;
  if (!data) return <Skeleton aria-busy className="h-96" />;
  const { preorder } = data;
  const seller = preorder.role === "SELLER";
  const status = PREORDER_STATUS[preorder.status];
  const offer = preorder.offerAmount != null && preorder.currency ? formatPrice(preorder.offerAmount, preorder.currency) : null;

  return (
    <div className="mx-auto flex max-w-2xl flex-col gap-6">
      <Link href={seller ? "/seller/preorders" : "/account/preorders"}
        className="flex items-center gap-1 text-sm text-muted-foreground hover:text-foreground">
        <ArrowLeftIcon className="size-4" /> {seller ? "All reservations" : "My reservations"}
      </Link>

      <Card className="gap-5">
        <div className="flex items-start gap-3">
          <Link href={`/ads/${preorder.slug}`} className="shrink-0">
            {preorder.imageUrl ? (
              <Image src={preorder.imageUrl} alt="" width={96} height={72} unoptimized className="h-[72px] w-24 rounded-md object-cover" />
            ) : (
              <span className="flex h-[72px] w-24 items-center justify-center rounded-md bg-subtle text-muted-foreground">
                <CarFrontIcon className="size-6" />
              </span>
            )}
          </Link>
          <div className="flex min-w-0 flex-1 flex-col gap-1">
            <p className="text-sm text-muted-foreground">{seller ? "Reservation from a buyer" : "Your reservation"}</p>
            <h2 className="text-xl font-bold tracking-tight">
              <Link href={`/ads/${preorder.slug}`} className="hover:underline">{preorder.title}</Link>
            </h2>
            <p className="flex flex-wrap items-center gap-2 text-sm">
              <Badge variant={status.variant}>{status.label}</Badge>
              <span className="text-muted-foreground">{statusHint(preorder.status, preorder.role)}</span>
            </p>
          </div>
        </div>

        <dl className="grid gap-3 text-sm sm:grid-cols-2">
          {seller && (
            <div>
              <dt className="text-muted-foreground">Buyer</dt>
              <dd className="font-medium">{preorder.buyerName}</dd>
            </div>
          )}
          <div>
            <dt className="text-muted-foreground">{seller ? "Phone" : "Your phone"}</dt>
            <dd className="font-medium">
              {seller ? (
                <a href={`tel:${preorder.phone.replace(/[^\d+]/g, "")}`} className="flex items-center gap-1 text-primary hover:underline">
                  <PhoneIcon className="size-3.5" /> {preorder.phone}
                </a>
              ) : preorder.phone}
            </dd>
          </div>
          <div>
            <dt className="text-muted-foreground">Reserved</dt>
            <dd className="font-medium"><RelativeTime iso={preorder.createdAt} /></dd>
          </div>
          {offer && (
            <div>
              <dt className="text-muted-foreground">Offer</dt>
              <dd className="font-medium">{offer}</dd>
            </div>
          )}
          {preorder.message && (
            <div className="sm:col-span-2">
              <dt className="text-muted-foreground">Message</dt>
              <dd className="whitespace-pre-line">{preorder.message}</dd>
            </div>
          )}
        </dl>

        <Moves preorder={preorder} />
      </Card>

      <Card>
        <Notes detail={data} />
      </Card>
    </div>
  );
}
