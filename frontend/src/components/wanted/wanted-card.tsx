import { MapPinIcon, MegaphoneIcon } from "lucide-react";
import Link from "next/link";
import { Badge } from "@/components/ui/badge";
import { RelativeTime } from "@/components/ui/relative-time";
import { formatPriceShort } from "@/lib/listings/format";
import { describeQuery } from "@/lib/search/params";
import type { WantedRequest } from "@/lib/wanted/types";

/** One wanted request on the board or in a list: what, how much, where, and who. */
export function WantedCard({ request, showMatches = false }: { request: WantedRequest; showMatches?: boolean }) {
  return (
    <Link href={`/wanted/${request.id}`}
      className="flex h-full flex-col gap-3 rounded-xl border bg-card p-4 transition hover:border-primary/50 hover:shadow-sm">
      <div className="flex items-start justify-between gap-2">
        <span className="flex items-center gap-2 font-semibold">
          <MegaphoneIcon className="size-4 shrink-0 text-primary" />
          <span className="line-clamp-2">{request.title}</span>
        </span>
        {!request.open ? <Badge variant="secondary">Closed</Badge> : request.mine ? <Badge variant="outline">Yours</Badge> : null}
      </div>
      <p className="text-sm text-muted-foreground">{describeQuery(request.queryString)}</p>
      {request.description && <p className="line-clamp-2 text-sm">{request.description}</p>}
      <div className="mt-auto flex flex-wrap items-center gap-x-4 gap-y-1 text-xs text-muted-foreground">
        {request.budget != null && <span className="font-semibold text-foreground">Budget {formatPriceShort(request.budget, "LKR")}</span>}
        {request.placeName && <span className="flex items-center gap-1"><MapPinIcon className="size-3.5" /> {request.placeName}</span>}
        <span>{request.buyerName} · <RelativeTime iso={request.createdAt} /></span>
        {showMatches && <span>{request.matchCount === 1 ? "1 match" : `${request.matchCount} matches`}</span>}
      </div>
    </Link>
  );
}
