"use client";

import { useQueryClient } from "@tanstack/react-query";
import { CalendarClockIcon, LogOutIcon } from "lucide-react";
import { useState, type FormEvent, type ReactNode } from "react";
import { toast } from "sonner";
import { Alert } from "@/components/ui/alert";
import { Avatar } from "@/components/ui/avatar";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { describedBy, FormField } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { PasswordInput } from "@/components/ui/password-input";
import { errorMessage } from "@/lib/api/problem";
import { authApi } from "@/lib/auth/api";
import { useAuthStore } from "@/lib/auth/store";
import { preorderKeys } from "@/lib/preorders/hooks";

/** The page stays put when someone signs in or out, so the last person's pre-orders must go. */
function useForgetPreorders() {
  const queryClient = useQueryClient();
  return () => queryClient.removeQueries({ queryKey: preorderKeys.mine });
}

/**
 * Signing in with a MarketWave account on a dealer's own site, for pre-orders. Email and
 * password only: Google sign-in is set up for MarketWave's own address. Creating an account or
 * resetting a password happens on MarketWave.
 */
export function SiteSignInDialog({ trigger, marketplaceUrl, storeName }: {
  trigger: ReactNode;
  marketplaceUrl: string;
  storeName: string;
}) {
  const [open, setOpen] = useState(false);
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [errors, setErrors] = useState<{ email?: string; password?: string; form?: string }>({});
  const [busy, setBusy] = useState(false);
  const forgetPreorders = useForgetPreorders();

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    const found: typeof errors = {};
    if (!/^\S+@\S+\.\S+$/.test(email.trim())) found.email = "Enter your email address.";
    if (!password) found.password = "Enter your password.";
    setErrors(found);
    if (Object.keys(found).length > 0) return;
    setBusy(true);
    try {
      forgetPreorders();
      const { user } = await authApi.login(email.trim(), password);
      toast.success(`Signed in as ${user.firstName}`);
      setOpen(false);
      setPassword("");
    } catch (error) {
      setErrors({ form: errorMessage(error) });
    } finally {
      setBusy(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild>{trigger}</DialogTrigger>
      <DialogContent>
        <DialogTitle>Sign in with MarketWave</DialogTitle>
        <DialogDescription>
          {storeName}&apos;s pre-orders run on MarketWave. Use your MarketWave account to register and follow your vehicle.
        </DialogDescription>
        <form method="post" onSubmit={submit} noValidate className="flex flex-col gap-4">
          {errors.form && <Alert variant="error">{errors.form}</Alert>}
          <FormField id="site-email" label="Email" error={errors.email}>
            <Input {...describedBy("site-email", errors.email)} type="email" autoComplete="email" value={email}
              onChange={(event) => setEmail(event.target.value)} />
          </FormField>
          <FormField id="site-password" label="Password" error={errors.password}>
            <PasswordInput {...describedBy("site-password", errors.password)} autoComplete="current-password" value={password}
              onChange={(event) => setPassword(event.target.value)} />
          </FormField>
          <Button type="submit" pending={busy}>Sign in</Button>
          <p className="flex flex-wrap justify-between gap-2 text-sm">
            <a href={`${marketplaceUrl}/register`} target="_blank" rel="noopener noreferrer" className="font-medium text-primary-text hover:underline">
              Create a MarketWave account
            </a>
            <a href={`${marketplaceUrl}/forgot-password`} target="_blank" rel="noopener noreferrer" className="text-muted-foreground hover:text-foreground">
              Forgot your password?
            </a>
          </p>
        </form>
      </DialogContent>
    </Dialog>
  );
}

/** In a dealer site's header: sign in, or who is signed in with their pre-orders and sign out. */
export function SiteAccount({ marketplaceUrl, storeName }: { marketplaceUrl: string; storeName: string }) {
  const status = useAuthStore((state) => state.status);
  const user = useAuthStore((state) => state.user);
  const forgetPreorders = useForgetPreorders();

  if (status === "loading") return <span aria-hidden className="h-9 w-16" />;
  if (status !== "authenticated" || !user) {
    return (
      <SiteSignInDialog marketplaceUrl={marketplaceUrl} storeName={storeName}
        trigger={<Button variant="ghost" size="sm">Sign in</Button>} />
    );
  }

  const signOut = async () => {
    try {
      await authApi.logout();
      forgetPreorders();
      toast.success("Signed out");
    } catch (error) {
      toast.error(`Couldn't sign you out. ${errorMessage(error)}`);
    }
  };

  return (
    <DropdownMenu>
      <DropdownMenuTrigger className="rounded-pill" aria-label="Your account">
        <Avatar name={user.displayName} src={user.avatarUrl} className="size-9" />
      </DropdownMenuTrigger>
      <DropdownMenuContent align="end">
        <DropdownMenuLabel>
          <p className="font-medium">{user.displayName}</p>
          <p className="truncate text-xs text-muted-foreground">Signed in with MarketWave</p>
        </DropdownMenuLabel>
        <DropdownMenuSeparator />
        <DropdownMenuItem asChild>
          <a href={`${marketplaceUrl}/account/preorders`}><CalendarClockIcon /> My pre-orders</a>
        </DropdownMenuItem>
        <DropdownMenuItem onSelect={signOut}><LogOutIcon /> Sign out</DropdownMenuItem>
      </DropdownMenuContent>
    </DropdownMenu>
  );
}
