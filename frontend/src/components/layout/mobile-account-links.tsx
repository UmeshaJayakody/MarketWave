"use client";

import Link from "next/link";
import { useAuthStore } from "@/lib/auth/store";

const LINK = "rounded-md px-3 py-2 text-base hover:bg-muted";

/** The account part of the phone menu: sign in, or where signed-in people go. */
export function MobileAccountLinks() {
  const status = useAuthStore((state) => state.status);
  if (status === "loading") return null;
  if (status === "anonymous") {
    return <Link href="/login" className={LINK}>Sign in</Link>;
  }
  return (
    <>
      <Link href="/messages" className={LINK}>Messages</Link>
      <Link href="/account/notifications" className={LINK}>Notifications</Link>
      <Link href="/account" className={LINK}>My account</Link>
    </>
  );
}
