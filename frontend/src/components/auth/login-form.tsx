"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { useEffect, useState } from "react";
import { useForm } from "react-hook-form";
import { toast } from "sonner";
import { z } from "zod";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { describedBy, FormField } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { PasswordInput } from "@/components/ui/password-input";
import { errorMessage } from "@/lib/api/problem";
import { authApi } from "@/lib/auth/api";
import { safeNext } from "@/lib/auth/redirect";
import { useAuthStore } from "@/lib/auth/store";
import { useCustomerSite } from "@/lib/sites/customer";
import { AuthHeading } from "./auth-heading";
import { GoogleButton } from "./google-button";

const schema = z.object({
  email: z.email("Enter a valid email address"),
  password: z.string().min(1, "Enter your password"),
});

type Values = z.infer<typeof schema>;

/** MarketWave's sign-in; on a dealer's site, that site's customers' (email and password only). */
export function LoginForm() {
  const router = useRouter();
  const site = useCustomerSite();
  const next = safeNext(useSearchParams().get("next"), site ? "/account" : "/");
  const status = useAuthStore((state) => state.status);
  const [formError, setFormError] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<Values>({ resolver: zodResolver(schema) });

  useEffect(() => {
    if (status === "authenticated") router.replace(next);
  }, [status, next, router]);

  const onSubmit = handleSubmit(async ({ email, password }) => {
    setFormError(null);
    try {
      const { user } = await authApi.login(email, password);
      toast.success(`Welcome back, ${user.firstName}`);
    } catch (error) {
      setFormError(errorMessage(error));
    }
  });

  const onGoogle = async (credential: string) => {
    setFormError(null);
    try {
      await authApi.google(credential);
    } catch (error) {
      setFormError(errorMessage(error));
    }
  };

  return (
    <div className="flex flex-col gap-6">
      <AuthHeading title="Sign in">
        {site ? "New here?" : "New to MarketWave?"}{" "}
        <Link href={`/register${next !== "/" ? `?next=${encodeURIComponent(next)}` : ""}`} className="font-semibold text-primary hover:underline">
          Create an account
        </Link>
      </AuthHeading>

      {!site && <GoogleButton onCredential={onGoogle} />}

      {formError && <Alert variant="error">{formError}</Alert>}

      {/* POST: if the script has not loaded yet, a native submit must not put the password in the URL. */}
      <form method="post" onSubmit={onSubmit} noValidate className="flex flex-col gap-4">
        <FormField id="email" label="Email" error={errors.email?.message}>
          <Input type="email" autoComplete="email" {...describedBy("email", errors.email?.message)} {...register("email")} />
        </FormField>
        <FormField id="password" label="Password" error={errors.password?.message}>
          <PasswordInput autoComplete="current-password" {...describedBy("password", errors.password?.message)} {...register("password")} />
        </FormField>
        <Link href="/forgot-password" className="-mt-2 self-end text-xs font-medium text-primary hover:underline">
          Forgot password?
        </Link>
        <Button type="submit" size="lg" pending={isSubmitting} className="mt-1">
          Sign in
        </Button>
      </form>
    </div>
  );
}
