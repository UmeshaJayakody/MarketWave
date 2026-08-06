"use client";

import { useQueryClient } from "@tanstack/react-query";
import { ArrowLeftIcon, CarFrontIcon, HandshakeIcon, MapPinIcon, MegaphoneIcon, SearchIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { useParams } from "next/navigation";
import { toast } from "sonner";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { RelativeTime } from "@/components/ui/relative-time";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage } from "@/lib/api/problem";
import { loginUrl } from "@/lib/auth/redirect";
import { useAuthStore } from "@/lib/auth/store";
import { formatPrice, formatPriceShort } from "@/lib/listings/format";
import { describeQuery } from "@/lib/search/params";
import { wantedApi } from "@/lib/wanted/api";
import { useWantedMatches, useWantedRequest, wantedKeys } from "@/lib/wanted/hooks";
import type { WantedRequest } from "@/lib/wanted/types";
import { OfferDialog } from "./offer-dialog";

function Matches({ request }: { request: WantedRequest }) {
  const matches = useWantedMatches(request.id, true);
  if (matches.isError) return <Alert variant="error">{errorMessage(matches.error)}</Alert>;
  if (!matches.data) return <Skeleton className="h-40" />;
  if (matches.data.length === 0) {
    return (
      <p className="text-sm text-muted-foreground">
        Nothing yet. We&apos;ll tell you when a vehicle that fits is listed, or a seller offers one.
      </p>
    );
  }
  return (
    <ul aria-label="Matches" className="flex flex-col gap-3">
      {matches.data.map((match) => (
        <li key={match.adId}>
          <Link href={`/ads/${match.slug}`} className="flex gap-3 rounded-xl border bg-card p-3 transition hover:border-primary/50">
            {match.coverImageUrl ? (
              <Image src={match.coverImageUrl} alt="" width={96} height={72} unoptimized className="h-[72px] w-24 shrink-0 rounded-md object-cover" />
            ) : (
              <span className="flex h-[72px] w-24 shrink-0 items-center justify-center rounded-md bg-muted text-muted-foreground"><CarFrontIcon className="size-6" /></span>
            )}
            <span className="flex min-w-0 flex-1 flex-col gap-1">
              <span className="flex items-start justify-between gap-2">
                <span className="line-clamp-1 font-semibold">{match.title}</span>
                {match.offered ? <Badge variant="success"><HandshakeIcon /> Offered</Badge> : <Badge variant="secondary">Match</Badge>}
              </span>
              <span className="text-sm font-semibold text-primary">{formatPrice(match.price, match.currency)}</span>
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
  const { data: request, error } = useWantedRequest(id);

  if (error) return <Alert variant="error">{errorMessage(error)}</Alert>;
  if (!request) return <Skeleton className="h-96" />;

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
      <Link href={request.mine ? "/account/wanted" : "/wanted"} className="flex items-center gap-1 text-sm text-muted-foreground hover:text-foreground">
        <ArrowLeftIcon className="size-4" /> {request.mine ? "My wanted requests" : "All wanted requests"}
      </Link>
      <Card className="gap-4">
        <div className="flex items-start justify-between gap-3">
          <div className="flex min-w-0 flex-col gap-1">
            <p className="flex items-center gap-1.5 text-sm text-muted-foreground"><MegaphoneIcon className="size-4 text-primary" /> Wanted</p>
            <h1 className="text-2xl font-bold tracking-tight">{request.title}</h1>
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
          <h2 className="font-semibold">Vehicles for you ({request.matchCount})</h2>
          <Matches request={request} />
        </Card>
      )}
    </div>
  );
}
