"use client";

import { usePathname, useRouter } from "next/navigation";
import { useEffect, type ReactNode } from "react";
import { Skeleton } from "@/components/ui/skeleton";
import { loginUrl } from "@/lib/auth/redirect";
import { hasRole, useAuthStore } from "@/lib/auth/store";
import type { Role } from "@/lib/auth/types";

/**
 * Client-side guard for signed-in areas. The access token lives only in the browser's
 * memory, so this is a UX guard; the API enforces access on every request regardless.
 */
export function RequireAuth({ children, role }: { children: ReactNode; role?: Role }) {
  const router = useRouter();
  const pathname = usePathname();
  const status = useAuthStore((state) => state.status);
  const user = useAuthStore((state) => state.user);

  useEffect(() => {
    if (status === "anonymous") router.replace(loginUrl(pathname));
  }, [status, pathname, router]);

  if (status !== "authenticated") {
    return (
      <div className="flex flex-col gap-4" aria-busy>
        <Skeleton className="h-8 w-48" />
        <Skeleton className="h-40 w-full" />
      </div>
    );
  }

  if (role && !hasRole(user, role)) {
    return <p className="text-muted-foreground">You don&apos;t have access to this page.</p>;
  }

  return children;
}
