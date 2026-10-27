"use client";

import { useQueryClient } from "@tanstack/react-query";
import { CalendarClockIcon, CarFrontIcon, MailIcon, MegaphoneIcon, PhoneIcon, SendIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { useParams } from "next/navigation";
import { useState, type FormEvent } from "react";
import { toast } from "sonner";
import { BackLink } from "@/components/ui/back-link";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { ChatBubble } from "@/components/chat/chat-bubble";
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { EmptyState } from "@/components/ui/empty-state";
import { describedBy, FormField } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import { QueryError } from "@/components/ui/query-state";
import { ReasonDialog } from "@/components/ui/reason-dialog";
import { RelativeTime } from "@/components/ui/relative-time";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage, isApiError } from "@/lib/api/problem";
import { formatPrice } from "@/lib/listings/format";
import { preordersApi } from "@/lib/preorders/api";
import { preorderKeys, usePreorder } from "@/lib/preorders/hooks";
import { holdsPlace, isActive, PREORDER_STATUS, statusHint } from "@/lib/preorders/status";
import type { HistoryLine, PreorderDetail as Detail } from "@/lib/preorders/types";
import { usePaths } from "@/lib/sites/customer";
import { StageSteps } from "./parts";

function useApply(id: string) {
  const queryClient = useQueryClient();
  return (detail: Detail) => {
    queryClient.setQueryData(preorderKeys.detail(id), detail);
    void queryClient.invalidateQueries({ queryKey: preorderKeys.all, predicate: (query) => query.queryKey[1] !== "detail" });
  };
}

/** The dealer moves this person to another stage, with a note they'll see. */
function MoveStage({ detail }: { detail: Detail }) {
  const queryClient = useQueryClient();
  const { registration } = detail;
  const [stageKey, setStageKey] = useState(registration.stageKey);
  const [note, setNote] = useState("");
  const [busy, setBusy] = useState(false);

  const move = async (event: FormEvent) => {
    event.preventDefault();
    setBusy(true);
    try {
      await preordersApi.moveToStage(registration.adId, [registration.id], stageKey, note.trim() || undefined);
      await queryClient.invalidateQueries({ queryKey: preorderKeys.all });
      setNote("");
      toast.success(`${registration.buyerName} is told`);
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };

  return (
    <form method="post" onSubmit={move} className="flex flex-col gap-3">
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="move-stage" label="Stage">
          <NativeSelect id="move-stage" value={stageKey} onChange={(event) => setStageKey(event.target.value)}>
            {detail.steps.map((step) => <option key={step.key} value={step.key}>{step.label}</option>)}
          </NativeSelect>
        </FormField>
        <FormField id="move-note" label="Note for them (optional)">
          <Input id="move-note" maxLength={500} placeholder="Left Yokohama on Monday" value={note}
            onChange={(event) => setNote(event.target.value)} />
        </FormField>
      </div>
      <Button type="submit" pending={busy} disabled={stageKey === registration.stageKey && !note.trim()} className="self-start">
        Update stage
      </Button>
    </form>
  );
}

/** The dealer notes a deposit the buyer paid them directly; MarketWave never handles the money. */
function RecordDeposit({ detail }: { detail: Detail }) {
  const apply = useApply(detail.registration.id);
  const [open, setOpen] = useState(false);
  const [form, setForm] = useState({ amount: "", reference: "", paidOn: "" });
  const [errors, setErrors] = useState<{ amount?: string; paidOn?: string }>({});
  const [busy, setBusy] = useState(false);

  const openDialog = (next: boolean) => {
    // Today, in Sri Lanka, picked when the dialog opens (not while rendering).
    if (next && !form.paidOn) setForm({ ...form, paidOn: new Date().toLocaleDateString("en-CA", { timeZone: "Asia/Colombo" }) });
    setOpen(next);
  };

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    const found: typeof errors = {};
    if (!(Number(form.amount) > 0)) found.amount = "Enter the amount paid.";
    if (!form.paidOn) found.paidOn = "Enter the day it was paid.";
    setErrors(found);
    if (Object.keys(found).length > 0) return;
    setBusy(true);
    try {
      apply(await preordersApi.recordDeposit(detail.registration.id, {
        amount: Number(form.amount), reference: form.reference.trim() || undefined, paidOn: form.paidOn,
      }));
      toast.success("Deposit recorded. The buyer gets a note of it.");
      setOpen(false);
    } catch (error) {
      if (isApiError(error) && error.problem.field === "paidOn") setErrors({ paidOn: error.message });
      else toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={openDialog}>
      <DialogTrigger asChild>
        <Button variant="outline">{detail.registration.deposit ? "Change deposit" : "Record a deposit"}</Button>
      </DialogTrigger>
      <DialogContent>
        <DialogTitle>Record a deposit</DialogTitle>
        <DialogDescription>
          For a deposit the buyer paid you directly (bank transfer, card or cash). MarketWave keeps a note of it; no
          money goes through MarketWave.
        </DialogDescription>
        <form method="post" onSubmit={submit} noValidate className="flex flex-col gap-4">
          <FormField id="deposit-amount" label={`Amount (${detail.registration.deposit?.currency ?? "LKR"})`} error={errors.amount}>
            <Input {...describedBy("deposit-amount", errors.amount)} type="number" inputMode="numeric" min={1}
              value={form.amount} onChange={(event) => setForm({ ...form, amount: event.target.value })} />
          </FormField>
          <div className="grid gap-4 sm:grid-cols-2">
            <FormField id="deposit-date" label="Paid on" error={errors.paidOn}>
              <Input {...describedBy("deposit-date", errors.paidOn)} type="date" value={form.paidOn}
                onChange={(event) => setForm({ ...form, paidOn: event.target.value })} />
            </FormField>
            <FormField id="deposit-reference" label="Reference (optional)">
              <Input id="deposit-reference" maxLength={60} placeholder="Bank slip number" value={form.reference}
                onChange={(event) => setForm({ ...form, reference: event.target.value })} />
            </FormField>
          </div>
          <Button type="submit" pending={busy}>Record deposit</Button>
        </form>
      </DialogContent>
    </Dialog>
  );
}

function Messages({ detail }: { detail: Detail }) {
  const apply = useApply(detail.registration.id);
  const [text, setText] = useState("");
  const [busy, setBusy] = useState(false);
  const open = holdsPlace(detail.registration.status);

  const send = async (event: FormEvent) => {
    event.preventDefault();
    if (!text.trim()) return;
    setBusy(true);
    try {
      apply(await preordersApi.post(detail.registration.id, text.trim()));
      setText("");
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };

  return (
    <section aria-labelledby="messages-heading" className="flex flex-col gap-3">
      <h2 id="messages-heading" className="text-lg font-semibold tracking-tight">Messages</h2>
      {detail.messages.length === 0 ? (
        <p className="text-sm text-muted-foreground">No messages yet. The other side is told about each one.</p>
      ) : (
        <ol aria-label="Messages" className="flex flex-col gap-2">
          {detail.messages.map((message) => (
            <li key={message.id} className="flex flex-col gap-0.5">
              <ChatBubble mine={message.mine}>{message.body}</ChatBubble>
              <span className={message.mine ? "self-end px-1 text-xs text-muted-foreground" : "px-1 text-xs text-muted-foreground"}>
                {message.from}
                {message.broadcast && <> · <MegaphoneIcon aria-hidden className="inline size-3" /> to everyone registered</>}
                {" · "}<RelativeTime iso={message.sentAt} />
              </span>
            </li>
          ))}
        </ol>
      )}
      {open ? (
        <form method="post" onSubmit={send} className="flex items-end gap-2">
          <Textarea aria-label="Write a message" rows={2} maxLength={2000} value={text}
            onChange={(event) => setText(event.target.value)} />
          <Button type="submit" pending={busy} disabled={!text.trim()} className="shrink-0"><SendIcon /> Send</Button>
        </form>
      ) : (
        <p className="text-sm text-muted-foreground">This pre-order is closed.</p>
      )}
    </section>
  );
}

const HISTORY: Record<HistoryLine["kind"], (line: HistoryLine) => string> = {
  REGISTERED: () => "Registered",
  STAGE: (line) => `Moved to ${line.stage}`,
  DEPOSIT: (line) => `Deposit recorded: ${line.note}`,
  CANCELLED: () => "Cancelled",
  REMOVED: () => "Removed by the dealer",
};

/** One registration, from either side: the vehicle, every stage, the deposit, and the messages. */
export function PreorderDetail() {
  const { id } = useParams<{ id: string }>();
  const paths = usePaths();
  const query = usePreorder(id);
  const apply = useApply(id);
  const { data, error } = query;

  if (isApiError(error) && (error.status === 404 || error.status === 403)) {
    return (
      <EmptyState icon={<CalendarClockIcon />} title="This pre-order isn't here"
        action={<Button asChild variant="outline"><Link href="/account/preorders">My pre-orders</Link></Button>}>
        The link may be wrong, or the pre-order belongs to another account.
      </EmptyState>
    );
  }
  if (error) return <QueryError error={error} retry={() => void query.refetch()} retrying={query.isFetching} />;
  if (!data) return <Skeleton aria-busy className="mx-auto h-96 max-w-3xl" />;
  const { registration } = data;
  const dealer = registration.role === "SELLER";
  const status = PREORDER_STATUS[registration.status];

  return (
    <div className="mx-auto flex max-w-3xl flex-col gap-6">
      <BackLink href={dealer ? `/seller/preorders/${registration.adId}` : "/account/preorders"}>
        {dealer ? "Everyone registered for this vehicle" : "My pre-orders"}
      </BackLink>

      <Card className="gap-5">
        <div className="flex items-start gap-3">
          <Link href={paths.ad(registration.slug)} className="shrink-0">
            {registration.imageUrl ? (
              <Image src={registration.imageUrl} alt="" width={96} height={72} unoptimized className="h-[72px] w-24 bg-subtle object-cover" />
            ) : (
              <span className="flex h-[72px] w-24 items-center justify-center bg-subtle text-muted-foreground">
                <CarFrontIcon className="size-6" />
              </span>
            )}
          </Link>
          <div className="flex min-w-0 flex-1 flex-col gap-1">
            <p className="eyebrow">{dealer ? `Pre-order from ${registration.buyerName}` : "Your pre-order"}</p>
            <h1 className="heading">
              <Link href={paths.ad(registration.slug)} className="hover:underline">{registration.title}</Link>
            </h1>
            <p className="flex flex-wrap items-center gap-2 text-sm">
              <Badge variant={status.variant}>{status.label}</Badge>
              <span className="text-muted-foreground">{statusHint(registration, registration.role)}</span>
            </p>
          </div>
        </div>

        <dl className="grid gap-3 border-t pt-4 text-sm sm:grid-cols-2">
          {dealer && (
            <>
              <div>
                <dt className="text-muted-foreground">Buyer</dt>
                <dd className="font-medium">{registration.buyerName}</dd>
              </div>
              <div>
                <dt className="text-muted-foreground">Phone</dt>
                <dd>
                  <a href={`tel:${registration.phone.replace(/[^\d+]/g, "")}`} className="flex items-center gap-1 font-medium text-primary-text hover:underline">
                    <PhoneIcon className="size-3.5" /> {registration.phone}
                  </a>
                </dd>
              </div>
              {registration.email && (
                <div>
                  <dt className="text-muted-foreground">Email</dt>
                  <dd>
                    <a href={`mailto:${registration.email}`} className="flex items-center gap-1 font-medium text-primary-text hover:underline">
                      <MailIcon className="size-3.5" /> {registration.email}
                    </a>
                  </dd>
                </div>
              )}
            </>
          )}
          <div>
            <dt className="text-muted-foreground">Registered</dt>
            <dd className="font-medium"><RelativeTime iso={registration.createdAt} /></dd>
          </div>
          <div>
            <dt className="text-muted-foreground">Deposit</dt>
            <dd className="font-medium">
              {registration.deposit ? (
                <>
                  {formatPrice(registration.deposit.amount, registration.deposit.currency ?? "LKR")}, paid {registration.deposit.paidOn}
                  {registration.deposit.reference && <span className="text-muted-foreground"> ({registration.deposit.reference})</span>}
                </>
              ) : <span className="text-muted-foreground">None recorded</span>}
            </dd>
          </div>
          {registration.message && (
            <div className="sm:col-span-2">
              <dt className="text-muted-foreground">{dealer ? "Their message" : "Your message"}</dt>
              <dd className="whitespace-pre-line">{registration.message}</dd>
            </div>
          )}
          {registration.closedReason && (
            <div className="sm:col-span-2">
              <dt className="text-muted-foreground">Reason</dt>
              <dd>{registration.closedReason}</dd>
            </div>
          )}
        </dl>

        {dealer ? (
          holdsPlace(registration.status) && (
            <div className="flex flex-col gap-4 border-t pt-4">
              <MoveStage detail={data} />
              <div className="flex flex-wrap gap-2">
                <RecordDeposit detail={data} />
                {isActive(registration.status) && (
                  <ReasonDialog trigger={<Button variant="ghost" className="text-destructive">Remove</Button>}
                    title={`Remove ${registration.buyerName}?`} confirmLabel="Remove" maxLength={300}
                    description="They lose their place and are told why. This can't be undone."
                    presets={["Couldn't reach them", "Didn't pay the deposit", "Asked to be removed"]}
                    onConfirm={async (reason) => {
                      try {
                        apply(await preordersApi.remove(registration.id, reason));
                        toast.success("Removed. Their place is free again.");
                      } catch (failure) {
                        toast.error(errorMessage(failure));
                      }
                    }} />
                )}
              </div>
            </div>
          )
        ) : (
          isActive(registration.status) && (
            <div className="border-t pt-4">
              <ReasonDialog trigger={<Button variant="outline">Cancel my pre-order</Button>}
                title="Cancel your pre-order?" confirmLabel="Cancel pre-order" optional maxLength={300}
                description="You give up your place, and the dealer is told. Ask the dealer about any deposit you paid."
                presets={["Bought one elsewhere", "Changed my mind", "Too long to wait"]}
                onConfirm={async (reason) => {
                  try {
                    apply(await preordersApi.cancel(registration.id, reason));
                    toast.success("Your pre-order is cancelled");
                  } catch (failure) {
                    toast.error(errorMessage(failure));
                  }
                }} />
            </div>
          )
        )}
      </Card>

      <div className="grid gap-6 lg:grid-cols-[1fr_1fr]">
        <Card className="gap-4">
          <h2 className="text-lg font-semibold tracking-tight">Progress</h2>
          <StageSteps steps={data.steps} />
          {data.history.length > 0 && (
            <details className="border-t pt-3 text-sm">
              <summary className="cursor-pointer text-muted-foreground">Full history</summary>
              <ol className="mt-2 flex flex-col gap-1.5">
                {data.history.map((line, index) => (
                  <li key={index} className="flex flex-wrap justify-between gap-x-3">
                    <span>{HISTORY[line.kind](line)}{line.kind !== "DEPOSIT" && line.note && <span className="text-muted-foreground"> · {line.note}</span>}</span>
                    <span className="text-xs text-muted-foreground">{line.by} · <RelativeTime iso={line.at} /></span>
                  </li>
                ))}
              </ol>
            </details>
          )}
        </Card>
        <Card>
          <Messages detail={data} />
        </Card>
      </div>
    </div>
  );
}
