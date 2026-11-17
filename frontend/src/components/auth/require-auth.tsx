"use client";

import { ShieldOffIcon } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, type ReactNode } from "react";
import { LogoLoader } from "@/components/layout/logo-loader";
import { Button } from "@/components/ui/button";
import { EmptyState } from "@/components/ui/empty-state";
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

  // One loading screen while the session is checked; the page's own data loads behind the same one.
  if (status !== "authenticated") return <LogoLoader className="min-h-[50vh]" />;

  if (role && ![role].flat().some((candidate) => hasRole(user, candidate))) {
    return (
      <EmptyState icon={<ShieldOffIcon />} title="You don&apos;t have access to this page"
        action={<Button asChild variant="outline"><Link href="/">Go to the home page</Link></Button>}>
        It&apos;s for another kind of account. If you think that&apos;s wrong, contact support.
      </EmptyState>
    );
  }

  return children;
}
