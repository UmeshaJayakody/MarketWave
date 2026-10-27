"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { CheckCircle2Icon } from "lucide-react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useState } from "react";
import { useForm, useWatch } from "react-hook-form";
import { z } from "zod";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { describedBy, FormField } from "@/components/ui/form-field";
import { PasswordInput } from "@/components/ui/password-input";
import { authApi } from "@/lib/auth/api";
import { passwordProblems } from "@/lib/auth/password";
import { applyServerErrors } from "@/lib/forms";
import { PasswordStrength } from "./password-strength";

const schema = z
  .object({
    newPassword: z.string().superRefine((value, ctx) => {
      const [problem] = passwordProblems(value);
      if (problem) ctx.addIssue({ code: "custom", message: problem });
    }),
    confirm: z.string(),
  })
  .superRefine((values, ctx) => {
    if (values.confirm !== values.newPassword) ctx.addIssue({ code: "custom", path: ["confirm"], message: "Passwords do not match" });
  });
type Values = z.infer<typeof schema>;

export function ResetPasswordForm() {
  const token = useSearchParams().get("token");
  const [done, setDone] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    control,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<Values>({ resolver: zodResolver(schema), defaultValues: { newPassword: "", confirm: "" } });
  const newPassword = useWatch({ control, name: "newPassword" });

  if (!token) {
    return (
      <Alert variant="error">
        This reset link is incomplete. <Link href="/forgot-password" className="font-medium underline">Request a new one</Link>.
      </Alert>
    );
  }

  if (done) {
    return (
      <div className="flex flex-col items-center gap-4 text-center">
        <CheckCircle2Icon className="size-12 text-success" />
        <h1 className="text-[2.25rem] leading-none font-bold tracking-[-0.04em]">Password updated</h1>
        <p className="text-muted-foreground">For your security, all devices were signed out. Sign in with your new password.</p>
        <Button asChild>
          <Link href="/login">Sign in</Link>
        </Button>
      </div>
    );
  }

  const onSubmit = handleSubmit(async ({ newPassword }) => {
    setFormError(null);
    try {
      await authApi.resetPassword(token, newPassword);
      setDone(true);
    } catch (error) {
      setFormError(applyServerErrors(error, setError, ["newPassword"]));
    }
  });

  return (
    <div className="flex flex-col gap-6">
      <h1 className="text-[2.25rem] leading-none font-bold tracking-[-0.04em]">Choose a new password</h1>
      {formError && (
        <Alert variant="error">
          {formError} <Link href="/forgot-password" className="font-medium underline">Request a new link</Link>
        </Alert>
      )}
      <form method="post" onSubmit={onSubmit} noValidate className="flex flex-col gap-4">
        <FormField id="newPassword" label="New password" error={errors.newPassword?.message}>
          <PasswordInput autoComplete="new-password" {...describedBy("newPassword", errors.newPassword?.message)} {...register("newPassword")} />
          <PasswordStrength password={newPassword} />
        </FormField>
        <FormField id="confirm" label="Confirm new password" error={errors.confirm?.message}>
          <PasswordInput autoComplete="new-password" {...describedBy("confirm", errors.confirm?.message)} {...register("confirm")} />
        </FormField>
        <Button type="submit" size="lg" disabled={isSubmitting}>
          {isSubmitting ? "Saving..." : "Save new password"}
        </Button>
      </form>
    </div>
  );
}
