"use client";

import { useRouter } from "next/navigation";
import { useCallback } from "react";
import { toast } from "sonner";
import { loginUrl } from "./redirect";

/**
 * For actions that need an account: says so ("Sign in to save ads"), with a Sign in button that
 * comes back to this page, instead of leaving the page without warning.
 */
export function useSignInPrompt() {
  const router = useRouter();
  return useCallback((what: string) => {
    toast(`Sign in to ${what}`, {
      description: "It takes a moment, and you'll come straight back here.",
      action: { label: "Sign in", onClick: () => router.push(loginUrl(window.location.pathname + window.location.search)) },
    });
  }, [router]);
}
