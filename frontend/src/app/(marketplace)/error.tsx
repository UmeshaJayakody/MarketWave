"use client";

import { ErrorPanel } from "@/components/layout/error-panel";

/** A marketplace page that failed to load, inside the usual header and footer. */
export default function MarketplaceError(props: { error: Error & { digest?: string }; retry: () => void }) {
  return <ErrorPanel {...props} />;
}
