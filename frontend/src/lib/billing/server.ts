import { cacheLife, cacheTag } from "next/cache";
import { query } from "@/lib/api/query";
import { serverGet } from "@/lib/api/server";
import type { PriceList } from "./types";

/** This month's public prices for a country; null when commerce-service cannot be reached. */
export async function getPriceList(country = "LK"): Promise<PriceList | null> {
  "use cache";
  cacheTag("pricing");
  try {
    const prices = await serverGet<PriceList>(`/api/v1/pricing${query({ country })}`);
    cacheLife("minutes");
    return prices;
  } catch {
    cacheLife("seconds");
    return null;
  }
}
