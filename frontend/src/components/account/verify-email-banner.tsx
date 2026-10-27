"use client";

import { useEffect, useState } from "react";
import { toast } from "sonner";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { errorMessage } from "@/lib/api/problem";
import { authApi } from "@/lib/auth/api";
import { useAuthStore } from "@/lib/auth/store";
import { useCustomerSite } from "@/lib/sites/customer";

const COOLDOWN_SECONDS = 60;

/** Until the email is confirmed: what it unlocks, and a resend that waits a minute between sends. */
export function VerifyEmailBanner() {
  const user = useAuthStore((state) => state.user);
  const site = useCustomerSite();
  const [sending, setSending] = useState(false);
  const [wait, setWait] = useState(0);

  useEffect(() => {
    if (wait <= 0) return;
    const timer = setTimeout(() => setWait((seconds) => seconds - 1), 1_000);
    return () => clearTimeout(timer);
  }, [wait]);

  if (!user || user.emailVerified) return null;

  const resend = async () => {
    setSending(true);
    try {
      await authApi.resendVerification();
      toast.success(`We sent a new link to ${user.email}`);
      setWait(COOLDOWN_SECONDS);
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setSending(false);
    }
  };

  return (
    <Alert variant="info" className="items-center">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <span>
          Confirm <span className="font-medium">{user.email}</span>{" "}
          {site ? "to pre-order vehicles and message us." : "to post ads and message sellers."}
        </span>
        <Button size="sm" variant="outline" onClick={resend} pending={sending} disabled={wait > 0}>
          {wait > 0 ? `Sent. Resend in ${wait}s` : "Resend email"}
        </Button>
      </div>
    </Alert>
  );
}
