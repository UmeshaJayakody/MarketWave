"use client";

import { useQueryClient } from "@tanstack/react-query";
import { FlagIcon, MessageSquareReplyIcon, StarIcon } from "lucide-react";
import { useId, useState, type FormEvent } from "react";
import { toast } from "sonner";
import { Stars } from "@/components/stations/parts";
import { Button } from "@/components/ui/button";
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
import { rentalsApi } from "@/lib/rentals/api";
import { useRentalReviews } from "@/lib/rentals/hooks";
import type { ReportReason, Review } from "@/lib/rentals/types";

const REASONS: { value: ReportReason; label: string }[] = [
  { value: "FALSE", label: "Not true, or not a real rental" },
  { value: "OFFENSIVE", label: "Rude or offensive" },
  { value: "SPAM", label: "Spam or an advert" },
  { value: "OTHER", label: "Something else" },
];

/** A vehicle's reviews, newest first, with the owner's replies (and Reply for the owner) and Report. */
export function RentalReviews({ slug, ownerId }: { slug: string; ownerId: string }) {
  const userId = useAuthStore((state) => state.user?.id);
  const [pages, setPages] = useState(1);
  return (
    <ul aria-label="Reviews" className="flex flex-col">
      {Array.from({ length: pages }, (_, page) => (
        <ReviewsPage key={page} slug={slug} page={page} owner={userId === ownerId} signedIn={Boolean(userId)}
          last={page === pages - 1} onMore={() => setPages((count) => count + 1)} />
      ))}
    </ul>
  );
}

function ReviewsPage({ slug, page, owner, signedIn, last, onMore }: {
  slug: string; page: number; owner: boolean; signedIn: boolean; last: boolean; onMore: () => void;
}) {
  const query = useRentalReviews(slug, page);
  return (
    <QueryState query={query} loading={<Skeleton className="h-24" />} isEmpty={(data) => page === 0 && data.items.length === 0}
      empty={<EmptyState icon={<StarIcon />} title="No reviews yet">Renters review a vehicle once their rental is over.</EmptyState>}>
      {(data) => (
        <>
          {data.items.map((review) => <ReviewItem key={review.id} review={review} slug={slug} owner={owner} signedIn={signedIn} />)}
          {last && data.hasMore && <li className="pt-4"><Button variant="outline" onClick={onMore}>Show more reviews</Button></li>}
        </>
      )}
    </QueryState>
  );
}

function ReviewItem({ review, slug, owner, signedIn }: { review: Review; slug: string; owner: boolean; signedIn: boolean }) {
  const [replying, setReplying] = useState(false);
  return (
    <li className="flex flex-col gap-2 border-b py-5 first:pt-0 last:border-b-0">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="font-semibold">{review.authorName}</p>
        <p className="flex items-center gap-2 text-xs text-muted-foreground">
          <Stars value={review.rating} /> <span className="sr-only">{review.rating} of 5 stars, </span>
          <RelativeTime iso={review.createdAt} />
        </p>
      </div>
      {review.comment && <p className="text-sm whitespace-pre-line text-pretty">{review.comment}</p>}
      {review.reply && !replying && (
        <div className="mt-1 border-l-2 border-brand bg-subtle px-4 py-3 text-sm">
          <p className="caps mb-1 text-[0.62rem] text-muted-foreground">The owner replied</p>
          <p className="whitespace-pre-line">{review.reply}</p>
        </div>
      )}
      {replying && <ReplyForm review={review} slug={slug} onDone={() => setReplying(false)} />}
      <div className="flex flex-wrap gap-1">
        {owner && !replying && (
          <Button variant="ghost" size="sm" onClick={() => setReplying(true)}>
            <MessageSquareReplyIcon /> {review.reply ? "Edit reply" : "Reply"}
          </Button>
        )}
        {signedIn && !owner && !review.mine && <ReportReview review={review} />}
      </div>
    </li>
  );
}

function ReplyForm({ review, slug, onDone }: { review: Review; slug: string; onDone: () => void }) {
  const id = useId();
  const queryClient = useQueryClient();
  const [busy, setBusy] = useState(false);
  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const text = String(new FormData(event.currentTarget).get("reply") ?? "").trim();
    setBusy(true);
    try {
      await rentalsApi.reply(review.id, text);
      await queryClient.invalidateQueries({ queryKey: ["rentals", "reviews", slug] });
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
  const id = useId();
  const [open, setOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    setBusy(true);
    try {
      await rentalsApi.report(review.id, data.get("reason") as ReportReason, String(data.get("note") ?? "").trim() || undefined);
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
