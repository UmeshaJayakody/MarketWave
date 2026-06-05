"use client";

import { toast } from "sonner";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { errorMessage } from "@/lib/api/problem";
import { authApi } from "@/lib/auth/api";
import { useAuthStore } from "@/lib/auth/store";

export function VerifyEmailBanner() {
  const user = useAuthStore((state) => state.user);
  if (!user || user.emailVerified) return null;

  const resend = async () => {
    try {
      await authApi.resendVerification();
      toast.success(`We sent a new link to ${user.email}`);
    } catch (error) {
      toast.error(errorMessage(error));
    }
  };

  return (
    <Alert variant="info" className="items-center">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <span>
          Confirm <span className="font-medium">{user.email}</span> to post ads and message sellers.
        </span>
        <Button size="sm" variant="outline" onClick={resend}>
          Resend email
        </Button>
      </div>
    </Alert>
  );
}
