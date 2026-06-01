"use client";

import { useEffect } from "react";
import { refreshSession } from "@/lib/api/client";
import { useAuthStore } from "./store";

const REFRESH_AHEAD_MS = 60_000;

/**
 * Restores the session on page load (the refresh cookie survives reloads, the in-memory
 * access token does not) and renews the access token shortly before it expires, so users
 * are not bounced to sign-in while they work.
 */
export function SessionBootstrap() {
  const expiresAt = useAuthStore((state) => state.expiresAt);

  useEffect(() => {
    void refreshSession();
  }, []);

  useEffect(() => {
    if (!expiresAt) return;
    const delay = Math.max(expiresAt - Date.now() - REFRESH_AHEAD_MS, 5_000);
    const timer = setTimeout(() => void refreshSession(), delay);
    return () => clearTimeout(timer);
  }, [expiresAt]);

  return null;
}
