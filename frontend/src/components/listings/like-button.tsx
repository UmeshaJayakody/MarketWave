"use client";

import { useQueryClient } from "@tanstack/react-query";
import { HeartIcon } from "lucide-react";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { toast } from "sonner";
import { errorMessage } from "@/lib/api/problem";
import { loginUrl } from "@/lib/auth/redirect";
import { useAuthStore } from "@/lib/auth/store";
import { listingsApi } from "@/lib/listings/api";
import { listingKeys, useLikedAds } from "@/lib/listings/hooks";
import { cn } from "@/lib/utils";

/**
 * Optimistic like: the heart fills immediately and rolls back if the request fails.
 * Anonymous visitors are sent to sign in and come back to the same page.
 */
export function LikeButton({
  adId,
  initialLiked,
  initialCount,
  compact,
}: {
  adId: string;
  initialLiked: boolean | null;
  initialCount: number;
  compact?: boolean;
}) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const status = useAuthStore((state) => state.status);
  const authenticated = status === "authenticated";
  const { data: likedAds } = useLikedAds();
  // Local result of this button's own clicks; until the first click, show what the server knows.
  const [own, setOwn] = useState<{ liked: boolean; count: number } | null>(null);
  const [busy, setBusy] = useState(false);

  const liked = own?.liked ?? (likedAds ? likedAds.some((ad) => ad.id === adId) : Boolean(initialLiked));
  const count = own?.count ?? initialCount;

  const toggle = async (event: React.MouseEvent) => {
    event.preventDefault();
    event.stopPropagation();
    if (!authenticated) {
      router.push(loginUrl(window.location.pathname + window.location.search));
      return;
    }
    const previous = { liked, count };
    const next = !liked;
    setOwn({ liked: next, count: Math.max(0, count + (next ? 1 : -1)) });
    setBusy(true);
    try {
      const state = next ? await listingsApi.like(adId) : await listingsApi.unlike(adId);
      setOwn({ liked: state.liked, count: state.likeCount });
      void queryClient.invalidateQueries({ queryKey: listingKeys.liked });
    } catch (error) {
      setOwn(previous);
      toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };

  return (
    <button
      type="button"
      onClick={toggle}
      // Until the session is restored we can't tell "save" from "sign in first".
      disabled={busy || status === "loading"}
      aria-pressed={liked}
      aria-label={liked ? "Remove from saved" : "Save this ad"}
      className={cn(
        "relative z-10 inline-flex items-center gap-1.5 rounded-pill text-sm font-medium transition",
        compact ? "size-9 justify-center bg-black/55 text-white backdrop-blur hover:bg-black/75" : "h-9 border border-foreground/30 px-3.5 hover:border-foreground",
      )}
    >
      <HeartIcon className={cn("size-4", liked && "fill-brand text-brand")} />
      {!compact && (
        <span>
          {liked ? "Saved" : "Save"}
          {count > 0 && ` · ${count}`}
        </span>
      )}
    </button>
  );
}
