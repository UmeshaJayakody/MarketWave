"use server";

import { updateTag } from "next/cache";
import { ADS_TAG, adTag } from "./server";

const SLUG = /^[a-z0-9-]{1,160}$/;

/**
 * Called after a seller changes an ad, so its page and the feeds show the change on the
 * next request (read-your-own-writes) rather than after the cache lifetime. It only
 * expires cache entries, never changes data, so it needs no authentication.
 */
export async function refreshAdPages(slug: string | null): Promise<void> {
  if (slug && SLUG.test(slug)) updateTag(adTag(slug));
  updateTag(ADS_TAG);
}
