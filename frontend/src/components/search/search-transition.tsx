"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { createContext, use, useCallback, useTransition, type ComponentProps, type MouseEvent, type ReactNode } from "react";
import { cn } from "@/lib/utils";

type SearchNavigation = { pending: boolean; navigate: (href: string) => void };

const SearchNavigationContext = createContext<SearchNavigation | null>(null);

/**
 * Changing a filter, the sort or the view re-renders the results on the server. Doing it in a
 * transition keeps the page as it is (no skeleton flash) while `pending` dims the results.
 */
export function SearchTransition({ children }: { children: ReactNode }) {
  const router = useRouter();
  const [pending, startTransition] = useTransition();
  const navigate = useCallback((href: string) => {
    startTransition(() => router.push(href, { scroll: false }));
  }, [router]);
  return <SearchNavigationContext value={{ pending, navigate }}>{children}</SearchNavigationContext>;
}

/** Navigate within the search; outside a SearchTransition, a plain router push. */
export function useSearchNavigation(): SearchNavigation {
  const context = use(SearchNavigationContext);
  const router = useRouter();
  return context ?? { pending: false, navigate: (href) => router.push(href, { scroll: false }) };
}

/** The results, dimmed and marked busy while the next ones load. */
export function PendingResults({ children, className }: { children: ReactNode; className?: string }) {
  const { pending } = useSearchNavigation();
  return (
    <div aria-busy={pending || undefined} data-pending={pending || undefined}
      className={cn("transition-opacity duration-200 data-pending:pointer-events-none data-pending:opacity-50", className)}>
      {children}
    </div>
  );
}

/** A link inside the search (a filter chip, list or map) that navigates in the search's transition. */
export function SearchLink({ href, onClick, ...props }: ComponentProps<typeof Link> & { href: string }) {
  const { navigate } = useSearchNavigation();
  const click = (event: MouseEvent<HTMLAnchorElement>) => {
    onClick?.(event);
    if (event.defaultPrevented || event.button !== 0 || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return;
    event.preventDefault();
    navigate(href);
  };
  return <Link href={href} scroll={false} onClick={click} {...props} />;
}
