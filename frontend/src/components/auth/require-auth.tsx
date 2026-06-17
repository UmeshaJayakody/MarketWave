"use client";

import { useRouter } from "next/navigation";
import { useEffect, type ReactNode } from "react";
import { Skeleton } from "@/components/ui/skeleton";
import { loginUrl } from "@/lib/auth/redirect";
import { hasRole, useAuthStore } from "@/lib/auth/store";
import type { Role } from "@/lib/auth/types";

/**
 * Client-side guard for signed-in areas. The access token lives only in the browser's
 * memory, so this is a UX guard; the API enforces access on every request regardless.
 * With `role`, any one of the given roles grants access.
 */
export function RequireAuth({ children, role }: { children: ReactNode; role?: Role | Role[] }) {
  const router = useRouter();
  const status = useAuthStore((state) => state.status);
  const user = useAuthStore((state) => state.user);

  useEffect(() => {
    // Read in the effect (not via usePathname) so the guard works on dynamic routes without a Suspense boundary.
    if (status === "anonymous") router.replace(loginUrl(window.location.pathname + window.location.search));
  }, [status, router]);

  if (status !== "authenticated") {
    return (
      <div className="flex flex-col gap-4" aria-busy>
        <Skeleton className="h-8 w-48" />
        <Skeleton className="h-40 w-full" />
      </div>
    );
  }

  if (role && ![role].flat().some((candidate) => hasRole(user, candidate))) {
    return <p className="text-muted-foreground">You don&apos;t have access to this page.</p>;
  }

  return children;
}
