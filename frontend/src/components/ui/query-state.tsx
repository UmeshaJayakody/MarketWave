"use client";

import type { UseQueryResult } from "@tanstack/react-query";
import { RotateCcwIcon } from "lucide-react";
import type { ReactNode } from "react";
import { errorMessage } from "@/lib/api/problem";
import { Alert } from "./alert";
import { Button } from "./button";

/**
 * Loading, failed, empty or ready: the four states of anything fetched in the browser, always
 * in that order, so a failure never looks like "nothing here" and a spinner never runs forever.
 */
export function QueryState<T>({
  query,
  loading,
  isEmpty,
  empty,
  children,
}: {
  query: UseQueryResult<T>;
  /** A skeleton shaped like the content. */
  loading: ReactNode;
  isEmpty?: (data: T) => boolean;
  empty?: ReactNode;
  children: (data: T) => ReactNode;
}) {
  if (query.isPending) return <div aria-busy>{loading}</div>;
  if (query.isError) return <QueryError error={query.error} retry={() => query.refetch()} retrying={query.isFetching} />;
  if (isEmpty?.(query.data) && empty) return <>{empty}</>;
  return <>{children(query.data)}</>;
}

/** What went wrong, and Try again. */
export function QueryError({ error, retry, retrying }: { error: unknown; retry: () => void; retrying?: boolean }) {
  return (
    <Alert variant="error">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <span>{errorMessage(error)}</span>
        <Button size="sm" variant="outline" onClick={retry} pending={retrying}>
          <RotateCcwIcon /> Try again
        </Button>
      </div>
    </Alert>
  );
}
