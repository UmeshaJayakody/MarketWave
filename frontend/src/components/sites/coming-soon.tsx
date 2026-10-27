import { PhoneIcon } from "lucide-react";
import { Button } from "@/components/ui/button";
import type { PublicStore } from "@/lib/sites/types";

const MARKETPLACE_URL = process.env.NEXT_PUBLIC_MARKETPLACE_URL ?? "http://localhost:3000";

/** Shown at a store's address until it publishes its website for the first time. */
export function ComingSoon({ store }: { store: PublicStore }) {
  return (
    <main className="flex flex-1 flex-col items-center justify-center gap-4 p-10 text-center">
      <p className="text-sm tracking-widest text-muted-foreground uppercase">Website coming soon</p>
      <h1 className="text-4xl font-bold">{store.name}</h1>
      {store.tagline && <p className="max-w-lg text-lg text-muted-foreground">{store.tagline}</p>}
      <div className="flex flex-wrap justify-center gap-3">
        {store.phone && (
          <Button asChild>
            <a href={`tel:${store.phone.replace(/[^\d+]/g, "")}`}><PhoneIcon /> {store.phone}</a>
          </Button>
        )}
        <Button asChild variant="outline">
          <a href={`${MARKETPLACE_URL}/vehicles?storeId=${store.id}`}>See our vehicles on MarketWave</a>
        </Button>
      </div>
    </main>
  );
}
