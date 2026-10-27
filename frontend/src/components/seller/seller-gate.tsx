"use client";

import { StoreIcon } from "lucide-react";
import { useState, type ReactNode } from "react";
import { toast } from "sonner";
import { VerifyEmailBanner } from "@/components/account/verify-email-banner";
import { Button } from "@/components/ui/button";
import { Card, CardDescription, CardTitle } from "@/components/ui/card";
import { refreshSession } from "@/lib/api/client";
import { errorMessage } from "@/lib/api/problem";
import { accountApi } from "@/lib/auth/api";
import { hasRole, useAuthStore } from "@/lib/auth/store";

/**
 * Selling needs the SELLER role (one click to switch on) and, to publish, a confirmed
 * email. Drafts can be prepared before confirming, so the banner informs, not blocks.
 * Use inside <RequireAuth>.
 */
export function SellerGate({ children }: { children: ReactNode }) {
  const user = useAuthStore((state) => state.user);
  const [busy, setBusy] = useState(false);

  if (!hasRole(user, "SELLER")) {
    const start = async () => {
      setBusy(true);
      try {
        await accountApi.becomeSeller();
        // The new role arrives in the next access token.
        await refreshSession();
        toast.success("You're a seller now. Let's post your first ad.");
      } catch (error) {
        toast.error(errorMessage(error));
      } finally {
        setBusy(false);
      }
    };
    return (
      <Card className="items-center gap-4 py-12 text-center">
        <StoreIcon className="size-10 text-primary" />
        <CardTitle className="text-xl">Start selling on MarketWave</CardTitle>
        <CardDescription className="max-w-md text-base">
          Post vehicle ads for free, manage them from your dashboard, and later open your own dealer website.
        </CardDescription>
        <Button size="lg" variant="accent" onClick={start} disabled={busy}>
          {busy ? "Setting up..." : "Become a seller"}
        </Button>
      </Card>
    );
  }

  return (
    <div className="flex flex-col gap-6">
      <VerifyEmailBanner />
      {children}
    </div>
  );
}
