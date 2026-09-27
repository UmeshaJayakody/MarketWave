"use client";

import { useQueryClient } from "@tanstack/react-query";
import { CarFrontIcon, HandshakeIcon, MapPinIcon, MegaphoneIcon, SearchIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { useParams } from "next/navigation";
import { toast } from "sonner";
import { BackLink } from "@/components/ui/back-link";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { EmptyState } from "@/components/ui/empty-state";
import { Price } from "@/components/ui/price";
import { QueryError, QueryState } from "@/components/ui/query-state";
import { RelativeTime } from "@/components/ui/relative-time";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage, isApiError } from "@/lib/api/problem";
import { loginUrl } from "@/lib/auth/redirect";
import { useAuthStore } from "@/lib/auth/store";
import { formatPriceShort } from "@/lib/listings/format";
import { describeQuery } from "@/lib/search/params";
import { wantedApi } from "@/lib/wanted/api";
import { useWantedMatches, useWantedRequest, wantedKeys } from "@/lib/wanted/hooks";
import type { WantedMatch, WantedRequest } from "@/lib/wanted/types";
import { OfferDialog } from "./offer-dialog";

function Matches({ request }: { request: WantedRequest }) {
  const matches = useWantedMatches(request.id, true);
  return (
    <QueryState query={matches} loading={<Skeleton className="h-40" />}
      isEmpty={(list) => list.length === 0}
      empty={
        <p className="text-sm text-muted-foreground">
          Nothing yet. We&apos;ll tell you when a vehicle that fits is listed, or a seller offers one.
        </p>
      }>
      {(list) => <MatchList matches={list} />}
    </QueryState>
  );
}

function MatchList({ matches }: { matches: WantedMatch[] }) {
  return (
    <ul aria-label="Matches" className="flex flex-col gap-3">
      {matches.map((match) => (
        <li key={match.adId}>
          <Link href={`/ads/${match.slug}`} className="flex gap-3 rounded-xl border bg-card p-3 transition-colors hover:border-foreground">
            {match.coverImageUrl ? (
              <Image src={match.coverImageUrl} alt="" width={96} height={72} unoptimized className="h-[72px] w-24 shrink-0 rounded-md bg-subtle object-cover" />
            ) : (
              <span className="flex h-[72px] w-24 shrink-0 items-center justify-center rounded-md bg-subtle text-muted-foreground"><CarFrontIcon className="size-6" /></span>
            )}
            <span className="flex min-w-0 flex-1 flex-col gap-1">
              <span className="flex items-start justify-between gap-2">
                <span className="line-clamp-1 font-semibold">{match.title}</span>
                {match.offered ? <Badge variant="success"><HandshakeIcon /> Offered</Badge> : <Badge variant="secondary">Match</Badge>}
              </span>
              <Price amount={match.price} currency={match.currency} size="sm" />
              {match.message && <span className="line-clamp-2 text-sm">“{match.message}”</span>}
              <span className="text-xs text-muted-foreground">
                {match.city && <>{match.city} · </>}<RelativeTime iso={match.matchedAt} />{!match.live && " · no longer for sale"}
              </span>
            </span>
          </Link>
        </li>
      ))}
    </ul>
  );
}

/** One wanted request: what the buyer wants; their matches (for them) or a way to offer a vehicle (for sellers). */
export function WantedDetail() {
  const { id } = useParams<{ id: string }>();
  const queryClient = useQueryClient();
  const status = useAuthStore((state) => state.status);
  const query = useWantedRequest(id);
  const { data: request, error } = query;

  if (isApiError(error) && error.status === 404) {
    return (
      <EmptyState icon={<MegaphoneIcon />} title="This request isn't here any more" className="mx-auto max-w-2xl"
        action={<Button asChild variant="outline"><Link href="/wanted">All wanted requests</Link></Button>}>
        The buyer may have closed it, or the link is wrong.
      </EmptyState>
    );
  }
  if (error) {
    return (
      <div className="mx-auto max-w-2xl">
        <QueryError error={error} retry={() => void query.refetch()} retrying={query.isFetching} />
      </div>
    );
  }
  if (!request) return <Skeleton aria-busy className="mx-auto h-96 max-w-2xl" />;

  const close = async () => {
    try {
      await wantedApi.close(request.id);
      void queryClient.invalidateQueries({ queryKey: wantedKeys.all });
      toast.success("Request closed");
    } catch (closeError) {
      toast.error(errorMessage(closeError));
    }
  };

  return (
    <div className="mx-auto flex max-w-2xl flex-col gap-6">
      <BackLink href={request.mine ? "/account/wanted" : "/wanted"}>
        {request.mine ? "My wanted requests" : "All wanted requests"}
      </BackLink>
      <Card className="gap-4">
        <div className="flex items-start justify-between gap-3">
          <div className="flex min-w-0 flex-col gap-1">
            <p className="eyebrow flex items-center gap-1.5"><MegaphoneIcon aria-hidden className="size-3.5" /> Wanted</p>
            <h1 className="heading">{request.title}</h1>
            <p className="text-sm text-muted-foreground">
              {request.buyerName} · posted <RelativeTime iso={request.createdAt} />
            </p>
          </div>
          {!request.open && <Badge variant="secondary">Closed</Badge>}
        </div>
        <dl className="grid gap-3 text-sm sm:grid-cols-2">
          <div className="sm:col-span-2">
            <dt className="text-muted-foreground">Looking for</dt>
            <dd className="font-medium">{describeQuery(request.queryString)}</dd>
          </div>
          {request.budget != null && (
            <div>
              <dt className="text-muted-foreground">Budget</dt>
              <dd className="font-medium">Up to {formatPriceShort(request.budget, "LKR")}</dd>
            </div>
          )}
          {request.placeName && (
            <div>
              <dt className="text-muted-foreground">Where</dt>
              <dd className="flex items-center gap-1 font-medium"><MapPinIcon className="size-3.5" /> {request.placeName} ({request.radiusKm} km)</dd>
            </div>
          )}
          {request.description && (
            <div className="sm:col-span-2">
              <dt className="text-muted-foreground">In their words</dt>
              <dd className="whitespace-pre-line">{request.description}</dd>
            </div>
          )}
        </dl>
        <div className="flex flex-wrap gap-2">
          <Button asChild variant="outline"><Link href={`/vehicles?${request.queryString}`}><SearchIcon /> Vehicles that fit</Link></Button>
          {request.mine ? (
            request.open && (
              <ConfirmDialog trigger={<Button variant="outline">Close request</Button>} title="Close this request?"
                description="It leaves the board and you stop hearing about matches." confirmLabel="Close request" destructive
                onConfirm={close} />
            )
          ) : request.open && status === "authenticated" ? (
            <OfferDialog request={request} />
          ) : request.open ? (
            <Button asChild><Link href={loginUrl(`/wanted/${request.id}`)}><HandshakeIcon /> Sign in to offer a vehicle</Link></Button>
          ) : null}
        </div>
      </Card>
      {request.mine && (
        <Card className="gap-4">
          <h2 className="text-lg font-semibold tracking-tight">Vehicles for you <span className="text-muted-foreground tabular-nums">({request.matchCount})</span></h2>
          <Matches request={request} />
        </Card>
      )}
    </div>
  );
}
