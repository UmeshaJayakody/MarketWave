"use client";

import { AlertTriangleIcon, BadgeCheckIcon, FlagIcon, LightbulbIcon, RefreshCwIcon, SparklesIcon, ThumbsDownIcon, ThumbsUpIcon } from "lucide-react";
import { useCallback, useEffect, useRef, useState } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { Label } from "@/components/ui/label";
import { NativeSelect } from "@/components/ui/native-select";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage, isApiError } from "@/lib/api/problem";
import { useAuthStore } from "@/lib/auth/store";
import { useSignInPrompt } from "@/lib/auth/use-sign-in-prompt";
import { compareApi } from "@/lib/compare/api";
import { shortName } from "@/lib/compare/format";
import type { CompareFacts, ReportReason, WriteUp, WriteUpState } from "@/lib/compare/types";
import { formatDate } from "@/lib/rentals/format";

/** How often to look while the write-up is being written, and for how long before giving up. */
const POLL_MS = 3000;
const POLL_FOR_MS = 4 * 60_000;

/**
 * The AI write-up of which is the better buy. Shown at once when it's stored; otherwise started
 * here (the facts above don't wait for it) and looked for every few seconds until it's written.
 */
export function WriteUpPanel({ left, right, initial }: { left: CompareFacts; right: CompareFacts; initial: WriteUpState }) {
  const [state, setState] = useState(initial);
  const [limited, setLimited] = useState(false);
  const started = useRef(false);

  const start = useCallback(async () => {
    try {
      const next = await compareApi.start(left.slug, right.slug);
      setLimited(false);
      setState(next);
    } catch (error) {
      if (isApiError(error) && error.status === 429) setLimited(true);
      else toast.error(errorMessage(error));
    }
  }, [left.slug, right.slug]);

  // Not written for these ads as they are now: start it once.
  useEffect(() => {
    if (started.current || (initial.status !== "NONE" && initial.status !== "STALE")) return;
    started.current = true;
    void start();
  }, [initial.status, start]);

  // Being written: look again every few seconds.
  useEffect(() => {
    if (state.status !== "GENERATING") return;
    const until = Date.now() + POLL_FOR_MS;
    const timer = setInterval(async () => {
      try {
        const latest = await compareApi.get(left.slug, right.slug);
        if (latest.writeUp.status !== "GENERATING" || Date.now() > until) setState(latest.writeUp);
      } catch {
        // A missed look is fine: the next one tries again.
      }
    }, POLL_MS);
    return () => clearInterval(timer);
  }, [state.status, left.slug, right.slug]);

  if (state.status === "NOT_FOR_SALE") return null;

  return (
    <section aria-labelledby="which" className="flex flex-col gap-4 border bg-card p-5 sm:p-6">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 id="which" className="heading flex items-center gap-2"><SparklesIcon aria-hidden className="size-5 text-primary" /> Which to buy</h2>
        <span className="caps rounded-pill bg-subtle px-2 py-0.5 text-[0.62rem] text-muted-foreground">Written by AI</span>
      </div>
      {limited ? (
        <p className="text-sm text-muted-foreground">You&apos;ve asked for a lot of new comparisons this hour. Try this one again later; the facts above are complete.</p>
      ) : state.status === "READY" && state.content ? (
        <Written writeUp={state.content} left={left} right={right} model={state.model} writtenAt={state.writtenAt} />
      ) : state.status === "UNAVAILABLE" ? (
        <p className="text-sm text-muted-foreground">The AI write-up isn&apos;t available right now. Everything above comes from the two ads.</p>
      ) : state.status === "FAILED" ? (
        <div className="flex flex-col items-start gap-3">
          <p className="flex items-center gap-2 text-sm"><AlertTriangleIcon aria-hidden className="size-4 text-warning" /> We couldn&apos;t write this comparison just now.</p>
          <Button variant="outline" size="sm" onClick={() => void start()}><RefreshCwIcon /> Try again</Button>
        </div>
      ) : (
        <div className="flex flex-col gap-3" aria-busy>
          <p role="status" className="text-sm text-muted-foreground">Writing the comparison from the two ads. It can take a minute; the facts above are all here meanwhile.</p>
          <Skeleton className="h-5 w-3/4" />
          <Skeleton className="h-5 w-2/3" />
          <div className="grid gap-4 sm:grid-cols-2"><Skeleton className="h-28" /><Skeleton className="h-28" /></div>
        </div>
      )}
    </section>
  );
}

function Written({ writeUp, left, right, model, writtenAt }: {
  writeUp: WriteUp; left: CompareFacts; right: CompareFacts; model: string | null; writtenAt: string | null;
}) {
  const winner = writeUp.verdict === "FIRST" ? left : writeUp.verdict === "SECOND" ? right : null;
  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-col gap-1 border-l-[3px] border-l-primary bg-primary/[0.06] px-4 py-3">
        <p className="flex items-center gap-2 font-semibold">
          <BadgeCheckIcon aria-hidden className="size-4 text-primary" />
          {winner ? <>Better buy for most people: the {shortName(winner)}</> : "It depends on what you need"}
        </p>
        {writeUp.verdictReason && <p className="text-sm text-muted-foreground">{writeUp.verdictReason}</p>}
      </div>
      <p className="max-w-prose text-pretty">{writeUp.summary}</p>
      <div className="grid gap-5 sm:grid-cols-2">
        <Side name={shortName(left)} pros={writeUp.firstPros} cons={writeUp.firstCons} goodFor={writeUp.firstGoodFor} checks={writeUp.firstChecks} />
        <Side name={shortName(right)} pros={writeUp.secondPros} cons={writeUp.secondCons} goodFor={writeUp.secondGoodFor} checks={writeUp.secondChecks} />
      </div>
      {writeUp.generalKnowledge.length > 0 && (
        <div className="flex flex-col gap-1.5 bg-subtle px-4 py-3 text-sm">
          <p className="caps flex items-center gap-1.5 text-[0.62rem] text-muted-foreground"><LightbulbIcon aria-hidden className="size-3.5" /> General knowledge about these models, not from the ads</p>
          {writeUp.generalKnowledge.map((note) => <p key={note}>{note}</p>)}
        </div>
      )}
      <div className="flex flex-wrap items-center justify-between gap-2 border-t pt-3 text-xs text-muted-foreground">
        <p>Written by AI{model ? ` (${model})` : ""}{writtenAt ? ` on ${formatDate(writtenAt.slice(0, 10))}` : ""} from the facts above. It can be wrong: check the vehicle and its papers.</p>
        <ReportWriteUp left={left.slug} right={right.slug} />
      </div>
    </div>
  );
}

function Side({ name, pros, cons, goodFor, checks }: { name: string; pros: string[]; cons: string[]; goodFor: string[]; checks: string[] }) {
  return (
    <div className="flex min-w-0 flex-col gap-3">
      <h3 className="font-semibold">{name}</h3>
      {pros.length > 0 && (
        <ul aria-label={`${name}: strengths`} className="flex flex-col gap-1.5 text-sm">
          {pros.map((pro) => <li key={pro} className="flex items-start gap-2"><ThumbsUpIcon aria-hidden className="mt-0.5 size-3.5 shrink-0 text-success" /> {pro}</li>)}
        </ul>
      )}
      {cons.length > 0 && (
        <ul aria-label={`${name}: weak points`} className="flex flex-col gap-1.5 text-sm">
          {cons.map((con) => <li key={con} className="flex items-start gap-2"><ThumbsDownIcon aria-hidden className="mt-0.5 size-3.5 shrink-0 text-muted-foreground" /> {con}</li>)}
        </ul>
      )}
      {goodFor.length > 0 && <p className="text-sm"><span className="text-muted-foreground">Good for:</span> {goodFor.join(", ")}</p>}
      {checks.length > 0 && <p className="text-sm"><span className="text-muted-foreground">Check before buying:</span> {checks.join(", ")}</p>}
    </div>
  );
}

const REASONS: { value: ReportReason; label: string }[] = [
  { value: "WRONG", label: "Something in it is wrong" },
  { value: "MISLEADING", label: "It's misleading or unfair" },
  { value: "OFFENSIVE", label: "It's rude or offensive" },
  { value: "OTHER", label: "Something else" },
];

function ReportWriteUp({ left, right }: { left: string; right: string }) {
  const user = useAuthStore((state) => state.user);
  const signIn = useSignInPrompt();
  const [open, setOpen] = useState(false);
  const [reason, setReason] = useState<ReportReason>("WRONG");
  const [busy, setBusy] = useState(false);
  const send = async () => {
    setBusy(true);
    try {
      await compareApi.report(left, right, reason);
      toast.success("Thanks. After a few reports it's written again.");
      setOpen(false);
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };
  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild>
        <Button variant="ghost" size="sm" className="h-7 text-xs text-muted-foreground" onClick={(event) => {
          if (!user) {
            event.preventDefault();
            signIn("report a comparison");
          }
        }}><FlagIcon /> Report</Button>
      </DialogTrigger>
      <DialogContent>
        <DialogTitle>Report this write-up</DialogTitle>
        <DialogDescription>When a few people report it, it&apos;s written again from the ads.</DialogDescription>
        <div className="flex flex-col gap-1.5">
          <Label htmlFor="report-reason">What&apos;s wrong with it?</Label>
          <NativeSelect id="report-reason" value={reason} onChange={(event) => setReason(event.target.value as ReportReason)}>
            {REASONS.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
          </NativeSelect>
        </div>
        <div className="flex justify-end gap-2">
          <Button variant="ghost" onClick={() => setOpen(false)}>Cancel</Button>
          <Button pending={busy} onClick={send}>Send report</Button>
        </div>
      </DialogContent>
    </Dialog>
  );
}
