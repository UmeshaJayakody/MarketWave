"use client";

import { useQueryClient } from "@tanstack/react-query";
import { FlagIcon, MessageSquareReplyIcon, StarIcon } from "lucide-react";
import { useRouter } from "next/navigation";
import { useId, useState, type FormEvent } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { EmptyState } from "@/components/ui/empty-state";
import { Label } from "@/components/ui/label";
import { NativeSelect } from "@/components/ui/native-select";
import { QueryState } from "@/components/ui/query-state";
import { RelativeTime } from "@/components/ui/relative-time";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage } from "@/lib/api/problem";
import { useAuthStore } from "@/lib/auth/store";
import { useSignInPrompt } from "@/lib/auth/use-sign-in-prompt";
import { refreshFinder } from "@/lib/stations/actions";
import { stationsApi } from "@/lib/stations/api";
import { formatRating } from "@/lib/stations/format";
import { useReviews } from "@/lib/stations/hooks";
import type { Rating, ReportReason, Review } from "@/lib/stations/types";
import { cn } from "@/lib/utils";
import { Stars } from "./parts";

const REASONS: { value: ReportReason; label: string }[] = [
  { value: "FALSE", label: "Not true, or not a real visit" },
  { value: "OFFENSIVE", label: "Rude or offensive" },
  { value: "SPAM", label: "Spam or an advert" },
  { value: "OTHER", label: "Something else" },
];

/**
 * A station's reviews: the average and how the stars spread, the viewer's own (write, change
 * or delete it), everyone else's newest first, the owner's replies, and Report.
 */
export function StationReviews({ stationId, slug, ownerId, rating }: {
  stationId: string;
  slug: string;
  ownerId: string;
  /** The average and spread, shown above (left out on the owner's own reviews tab). */
  rating?: Rating;
}) {
  const user = useAuthStore((state) => state.user);
  const [pages, setPages] = useState(1);
  const owner = user?.id === ownerId;
  return (
    <div className="flex flex-col gap-6">
      {rating && <RatingSummary rating={rating} />}
      {!owner && <YourReview stationId={stationId} slug={slug} />}
      <ul aria-label="Reviews" className="flex flex-col">
        {Array.from({ length: pages }, (_, page) => (
          <ReviewsPage key={page} slug={slug} stationId={stationId} page={page} owner={owner}
            last={page === pages - 1} onMore={() => setPages((count) => count + 1)} />
        ))}
      </ul>
    </div>
  );
}

function RatingSummary({ rating }: { rating: Rating }) {
  const average = formatRating(rating.average);
  if (!average || rating.count === 0) return null;
  return (
    <div className="grid gap-5 border bg-subtle p-5 sm:grid-cols-[auto_1fr] sm:items-center sm:gap-8">
      <div className="flex flex-col items-start gap-1">
        <p className="font-mono text-5xl leading-none font-semibold tabular-nums">{average}</p>
        <Stars value={rating.average ?? 0} />
        <p className="text-xs text-muted-foreground tabular-nums">{rating.count} {rating.count === 1 ? "review" : "reviews"}</p>
      </div>
      <dl className="flex flex-col gap-1.5">
        {[5, 4, 3, 2, 1].map((star) => {
          const count = rating.stars[String(star)] ?? 0;
          return (
            <div key={star} className="grid grid-cols-[3.5rem_1fr_2rem] items-center gap-3 text-xs">
              <dt className="tabular-nums">{star} {star === 1 ? "star" : "stars"}</dt>
              <dd className="h-1.5 overflow-hidden rounded-pill bg-border">
                <span className="block h-full bg-brand" style={{ width: `${(count / rating.count) * 100}%` }} />
              </dd>
              <dd className="text-right text-muted-foreground tabular-nums">{count}</dd>
            </div>
          );
        })}
      </dl>
    </div>
  );
}

/** Pages are fetched one by one as "Show more" is pressed; the viewer's own review comes with the first. */
function ReviewsPage({ slug, stationId, page, owner, last, onMore }: {
  slug: string;
  stationId: string;
  page: number;
  owner: boolean;
  last: boolean;
  onMore: () => void;
}) {
  const query = useReviews(slug, page);
  return (
    <QueryState query={query} loading={<Skeleton className="h-28" />}
      isEmpty={(data) => page === 0 && data.items.length === 0}
      empty={<EmptyState icon={<StarIcon />} title="No reviews yet">Been here? Say how it went.</EmptyState>}>
      {(data) => (
        <>
          {data.items.map((review) => <ReviewItem key={review.id} review={review} stationId={stationId} slug={slug} owner={owner} />)}
          {last && data.hasMore && (
            <li className="pt-4"><Button variant="outline" onClick={onMore}>Show more reviews</Button></li>
          )}
        </>
      )}
    </QueryState>
  );
}

function ReviewItem({ review, stationId, slug, owner }: { review: Review; stationId: string; slug: string; owner: boolean }) {
  const signedIn = useAuthStore((state) => state.status === "authenticated");
  const [replying, setReplying] = useState(false);
  return (
    <li className="flex flex-col gap-2 border-b py-5 first:pt-0 last:border-b-0">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="flex items-center gap-2">
          <span className="font-semibold">{review.authorName}</span>
          {review.mine && <span className="caps text-[0.62rem] text-primary">You</span>}
        </p>
        <p className="flex items-center gap-2 text-xs text-muted-foreground">
          <Stars value={review.rating} /> <span className="sr-only">{review.rating} of 5 stars, </span>
          <RelativeTime iso={review.createdAt} />
        </p>
      </div>
      {review.comment && <p className="text-sm whitespace-pre-line text-pretty">{review.comment}</p>}
      {review.reply && !replying && (
        <div className="mt-1 border-l-2 border-brand bg-subtle px-4 py-3 text-sm">
          <p className="caps mb-1 text-[0.62rem] text-muted-foreground">The station replied</p>
          <p className="whitespace-pre-line">{review.reply}</p>
        </div>
      )}
      {replying && <ReplyForm review={review} stationId={stationId} slug={slug} onDone={() => setReplying(false)} />}
      <div className="flex flex-wrap gap-1">
        {owner && !replying && (
          <Button variant="ghost" size="sm" onClick={() => setReplying(true)}>
            <MessageSquareReplyIcon /> {review.reply ? "Edit reply" : "Reply"}
          </Button>
        )}
        {signedIn && !review.mine && !owner && <ReportReview review={review} />}
      </div>
    </li>
  );
}

function ReplyForm({ review, stationId, slug, onDone }: { review: Review; stationId: string; slug: string; onDone: () => void }) {
  const id = useId();
  const queryClient = useQueryClient();
  const [busy, setBusy] = useState(false);
  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const text = String(new FormData(event.currentTarget).get("reply") ?? "").trim();
    setBusy(true);
    try {
      await stationsApi.reply(stationId, review.id, text);
      await queryClient.invalidateQueries({ queryKey: ["stations", "reviews", slug] });
      toast.success(text ? "Reply posted" : "Reply removed");
      onDone();
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };
  return (
    <form onSubmit={submit} className="flex flex-col gap-2">
      <Label htmlFor={id}>Your reply</Label>
      <Textarea id={id} name="reply" defaultValue={review.reply ?? ""} maxLength={1000} rows={3} autoFocus />
      <p className="text-xs text-muted-foreground">Everyone sees it under the review. Leave it empty to remove it.</p>
      <div className="flex gap-2">
        <Button type="submit" size="sm" pending={busy}>Post reply</Button>
        <Button size="sm" variant="ghost" onClick={onDone}>Cancel</Button>
      </div>
    </form>
  );
}

function ReportReview({ review }: { review: Review }) {
  const [open, setOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const id = useId();
  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    setBusy(true);
    try {
      await stationsApi.report(review.id, data.get("reason") as ReportReason, String(data.get("note") ?? "").trim() || undefined);
      toast.success("Thanks. A moderator will look at it.");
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
        <Button variant="ghost" size="sm" className="text-muted-foreground"><FlagIcon /> Report</Button>
      </DialogTrigger>
      <DialogContent>
        <DialogTitle>Report this review</DialogTitle>
        <DialogDescription>Moderators read every report. A review that breaks the rules is taken down.</DialogDescription>
        <form onSubmit={submit} className="flex flex-col gap-4">
          <div className="flex flex-col gap-1.5">
            <Label htmlFor={`${id}-reason`}>What&apos;s wrong with it?</Label>
            <NativeSelect id={`${id}-reason`} name="reason" defaultValue="FALSE">
              {REASONS.map((reason) => <option key={reason.value} value={reason.value}>{reason.label}</option>)}
            </NativeSelect>
          </div>
          <div className="flex flex-col gap-1.5">
            <Label htmlFor={`${id}-note`}>More detail (optional)</Label>
            <Textarea id={`${id}-note`} name="note" maxLength={500} rows={3} />
          </div>
          <div className="flex justify-end gap-2">
            <Button variant="ghost" onClick={() => setOpen(false)}>Cancel</Button>
            <Button type="submit" pending={busy}>Send report</Button>
          </div>
        </form>
      </DialogContent>
    </Dialog>
  );
}

/** The viewer's own review: a prompt to write one, or theirs to change or delete. */
function YourReview({ stationId, slug }: { stationId: string; slug: string }) {
  const status = useAuthStore((state) => state.status);
  const signIn = useSignInPrompt();
  const query = useReviews(slug, 0);
  const [editing, setEditing] = useState(false);
  const mine = query.data?.mine ?? null;

  if (status === "loading") return <Skeleton className="h-16" />;
  if (status !== "authenticated") {
    return (
      <div className="flex flex-wrap items-center justify-between gap-3 border p-4">
        <p className="text-sm">Been here? Help others choose.</p>
        <Button variant="outline" onClick={() => signIn("write a review")}><StarIcon /> Write a review</Button>
      </div>
    );
  }
  if (query.isPending) return <Skeleton className="h-16" />;
  if (mine && !editing) {
    return (
      <div className="flex flex-wrap items-center justify-between gap-3 border p-4">
        <p className="flex items-center gap-2 text-sm">
          You gave it <Stars value={mine.rating} /> <span className="sr-only">{mine.rating} of 5 stars</span>
        </p>
        <Button variant="outline" size="sm" onClick={() => setEditing(true)}>Change your review</Button>
      </div>
    );
  }
  if (!mine && !editing) {
    return (
      <div className="flex flex-wrap items-center justify-between gap-3 border p-4">
        <p className="text-sm">Been here? Help others choose.</p>
        <Button variant="outline" onClick={() => setEditing(true)}><StarIcon /> Write a review</Button>
      </div>
    );
  }
  return <ReviewForm stationId={stationId} slug={slug} mine={mine} onDone={() => setEditing(false)} />;
}

function ReviewForm({ stationId, slug, mine, onDone }: { stationId: string; slug: string; mine: Review | null; onDone: () => void }) {
  const id = useId();
  const router = useRouter();
  const queryClient = useQueryClient();
  const [rating, setRating] = useState(mine?.rating ?? 0);
  const [hover, setHover] = useState(0);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string>();

  const after = async (message: string) => {
    await queryClient.invalidateQueries({ queryKey: ["stations", "reviews", slug] });
    await refreshFinder();
    router.refresh();
    toast.success(message);
    onDone();
  };

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (rating < 1) {
      setError("Choose from one to five stars");
      return;
    }
    const comment = String(new FormData(event.currentTarget).get("comment") ?? "").trim();
    setBusy(true);
    try {
      await stationsApi.writeReview(stationId, rating, comment || undefined);
      await after(mine ? "Review changed" : "Thanks for your review");
    } catch (failure) {
      toast.error(errorMessage(failure));
    } finally {
      setBusy(false);
    }
  };

  return (
    <form onSubmit={submit} className="flex flex-col gap-4 border p-4">
      <fieldset className="flex flex-col gap-1.5">
        <legend className="mb-1 text-sm font-medium">Your rating</legend>
        <div role="radiogroup" aria-label="Stars" className="flex gap-1" onMouseLeave={() => setHover(0)}>
          {[1, 2, 3, 4, 5].map((star) => (
            <button key={star} type="button" role="radio" aria-checked={rating === star} aria-label={`${star} ${star === 1 ? "star" : "stars"}`}
              onMouseEnter={() => setHover(star)} onClick={() => { setRating(star); setError(undefined); }}
              className="p-0.5">
              <StarIcon className={cn("size-7 transition-colors", star <= (hover || rating) ? "fill-brand text-brand" : "text-border-strong")} />
            </button>
          ))}
        </div>
        {error && <p className="text-xs text-destructive">{error}</p>}
      </fieldset>
      <div className="flex flex-col gap-1.5">
        <Label htmlFor={id}>What was it like? (optional)</Label>
        <Textarea id={id} name="comment" defaultValue={mine?.comment ?? ""} maxLength={1000} rows={3}
          placeholder="The service, the price, how long it took" />
      </div>
      <div className="flex flex-wrap items-center gap-2">
        <Button type="submit" pending={busy}>{mine ? "Save changes" : "Post review"}</Button>
        <Button variant="ghost" onClick={onDone}>Cancel</Button>
        {mine && (
          <ConfirmDialog trigger={<Button variant="ghost" className="ml-auto text-destructive">Delete review</Button>}
            title="Delete your review?" description="It comes off the station's page, and its rating with it." confirmLabel="Delete" destructive
            onConfirm={async () => {
              try {
                await stationsApi.deleteReview(stationId);
                await after("Review deleted");
              } catch (failure) {
                toast.error(errorMessage(failure));
              }
            }} />
        )}
      </div>
    </form>
  );
}
