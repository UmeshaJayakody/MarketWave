"use client";

import { useQuery } from "@tanstack/react-query";
import { BookOpenIcon, ExternalLinkIcon, PaintbrushIcon, StoreIcon } from "lucide-react";
import Link from "next/link";
import { LogoLoader } from "@/components/layout/logo-loader";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardDescription, CardTitle } from "@/components/ui/card";
import { RelativeTime } from "@/components/ui/relative-time";
import { errorMessage } from "@/lib/api/problem";
import { storesApi } from "@/lib/sites/api";
import { siteUrl } from "@/lib/tenancy";
import { StoreProfileForm } from "./store-profile-form";

const ROOT_DOMAIN = process.env.NEXT_PUBLIC_ROOT_DOMAIN ?? "localhost:3000";
const PROTOCOL = ROOT_DOMAIN.startsWith("localhost") ? "http" : "https";

/** The seller's store: its website at a glance and its profile. */
export function StoreDashboard() {
  const mine = useQuery({ queryKey: ["stores", "mine"], queryFn: storesApi.mine });
  const store = mine.data?.find((s) => s.role === "OWNER") ?? mine.data?.[0];
  const details = useQuery({ queryKey: ["stores", store?.id], queryFn: () => storesApi.details(store!.id), enabled: Boolean(store) });

  if (mine.isPending || (store && details.isPending)) return <LogoLoader className="min-h-[50vh]" />;
  if (mine.isError || details.isError) return <Alert variant="error">{errorMessage(mine.error ?? details.error)}</Alert>;

  if (!store) {
    return (
      <Card className="items-center gap-4 py-12 text-center">
        <StoreIcon className="size-10 text-primary" />
        <CardTitle className="text-xl">Your own dealer website</CardTitle>
        <CardDescription className="max-w-md text-base">
          A branded site at yourname.{ROOT_DOMAIN.replace(/:\d+$/, "")} with your stock always up to date.
        </CardDescription>
        <Button asChild size="lg" variant="accent"><Link href="/dealers/join">Open your store</Link></Button>
      </Card>
    );
  }

  const live = siteUrl(store.handle, ROOT_DOMAIN, PROTOCOL);
  const canManage = details.data!.role !== "EDITOR";
  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="text-[1.75rem] leading-tight font-bold tracking-[-0.035em]">{store.name}</h2>
        <Badge variant="secondary">{details.data!.role.toLowerCase()}</Badge>
      </div>
      <Card className="gap-4">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div>
            <CardTitle>Website</CardTitle>
            <CardDescription>
              {store.published && store.publishedAt
                ? <>Live since <RelativeTime iso={store.publishedAt} /> at <a href={live} target="_blank" rel="noopener noreferrer" className="text-primary hover:underline">{live.replace(/^https?:\/\//, "")}</a></>
                : "Not published yet: visitors see a “coming soon” page."}
            </CardDescription>
          </div>
          <Badge variant={store.published ? "success" : "warning"}>{store.published ? "Live" : "Draft"}</Badge>
        </div>
        <div className="flex flex-wrap gap-2">
          <Button asChild><Link href={`/editor/${store.id}`}><PaintbrushIcon /> Edit website</Link></Button>
          <Button asChild variant="outline"><a href={live} target="_blank" rel="noopener noreferrer"><ExternalLinkIcon /> View site</a></Button>
          <Button asChild variant="outline"><Link href="/seller/store/blog"><BookOpenIcon /> Blog</Link></Button>
        </div>
      </Card>
      {canManage ? <StoreProfileForm key={details.dataUpdatedAt} details={details.data!} /> : (
        <p className="text-sm text-muted-foreground">An owner or manager edits the store profile.</p>
      )}
    </div>
  );
}
