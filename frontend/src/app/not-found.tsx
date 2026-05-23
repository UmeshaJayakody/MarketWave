import Link from "next/link";
import { Button } from "@/components/ui/button";

export default function NotFound() {
  return (
    <main className="flex flex-1 flex-col items-center justify-center gap-4 p-10 text-center">
      <p className="font-mono text-sm text-muted-foreground">404</p>
      <h1 className="text-3xl font-bold">We couldn&apos;t find that page</h1>
      <p className="max-w-md text-muted-foreground">It may have been sold, removed, or the link is mistyped.</p>
      <Button asChild>
        <Link href="/">Back to MarketWave</Link>
      </Button>
    </main>
  );
}
