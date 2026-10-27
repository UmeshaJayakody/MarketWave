"use client";

import { ErrorPanel } from "@/components/layout/error-panel";

/** Messages that failed to load, under the usual header. */
export default function MessagesError(props: { error: Error & { digest?: string }; retry: () => void }) {
  return <ErrorPanel {...props} />;
}
