"use client";

import { CheckCircle2Icon, Loader2Icon, XCircleIcon } from "lucide-react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useEffect, useRef, useState } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { errorMessage } from "@/lib/api/problem";
import { accountApi, authApi } from "@/lib/auth/api";
import { useAuthStore } from "@/lib/auth/store";
import { useCustomerSite } from "@/lib/sites/customer";

type State = { kind: "verifying" } | { kind: "verified" } | { kind: "failed"; message: string };

export function VerifyEmailStatus() {
  const token = useSearchParams().get("token");
  const authenticated = useAuthStore((state) => state.status === "authenticated");
  const site = useCustomerSite();
  const [state, setState] = useState<State>(token ? { kind: "verifying" } : { kind: "failed", message: "This link is incomplete." });
  const started = useRef(false);

  useEffect(() => {
    // Strict mode runs effects twice in development; the token is single-use, so send it once.
    if (!token || started.current) return;
    started.current = true;
    authApi
      .verifyEmail(token)
      .then(async () => {
        setState({ kind: "verified" });
        if (useAuthStore.getState().status === "authenticated") {
          useAuthStore.getState().setUser(await accountApi.me());
        }
      })
      .catch((error) => setState({ kind: "failed", message: errorMessage(error) }));
  }, [token]);

  const resend = async () => {
    try {
      await authApi.resendVerification();
      toast.success("We sent you a new link.");
    } catch (error) {
      toast.error(errorMessage(error));
    }
  };

  return (
    <div className="flex flex-col items-center gap-4 text-center">
      {state.kind === "verifying" && (
        <>
          <Loader2Icon className="size-12 animate-spin text-primary" />
          <h1 className="text-[2.25rem] leading-none font-bold tracking-[-0.04em]">Confirming your email...</h1>
        </>
      )}
      {state.kind === "verified" && (
        <>
          <CheckCircle2Icon className="size-12 text-success" />
          <h1 className="text-[2.25rem] leading-none font-bold tracking-[-0.04em]">Email confirmed</h1>
          <p className="text-muted-foreground">
            {site ? "Thanks! You can now pre-order vehicles and message us." : "Thanks! You can now post ads and message sellers."}
          </p>
          <Button asChild>
            <Link href="/">Start browsing</Link>
          </Button>
        </>
      )}
      {state.kind === "failed" && (
        <>
          <XCircleIcon className="size-12 text-destructive" />
          <h1 className="text-[2.25rem] leading-none font-bold tracking-[-0.04em]">We couldn&apos;t confirm your email</h1>
          <p className="text-muted-foreground">{state.message}</p>
          {authenticated ? (
            <Button onClick={resend}>Send a new link</Button>
          ) : (
            <Button asChild variant="outline">
              <Link href="/login?next=/account">Sign in to get a new link</Link>
            </Button>
          )}
        </>
      )}
    </div>
  );
}
