"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { useForm, useWatch } from "react-hook-form";
import { toast } from "sonner";
import { z } from "zod";
import { PasswordStrength } from "@/components/auth/password-strength";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { describedBy, FormField } from "@/components/ui/form-field";
import { PasswordInput } from "@/components/ui/password-input";
import { authApi } from "@/lib/auth/api";
import { passwordProblems } from "@/lib/auth/password";
import { useAuthStore } from "@/lib/auth/store";
import { applyServerErrors } from "@/lib/forms";

export function ChangePasswordForm() {
  const email = useAuthStore((state) => state.user?.email ?? "");
  const queryClient = useQueryClient();
  const [formError, setFormError] = useState<string | null>(null);

  const schema = z
    .object({
      currentPassword: z.string().min(1, "Enter your current password"),
      newPassword: z.string().superRefine((value, ctx) => {
        const [problem] = passwordProblems(value, email);
        if (problem) ctx.addIssue({ code: "custom", message: problem });
      }),
      confirm: z.string(),
    })
    .superRefine((values, ctx) => {
      if (values.confirm !== values.newPassword) ctx.addIssue({ code: "custom", path: ["confirm"], message: "Passwords do not match" });
    });
  type Values = z.infer<typeof schema>;

  const {
    register,
    handleSubmit,
    reset,
    control,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<Values>({ resolver: zodResolver(schema), defaultValues: { currentPassword: "", newPassword: "", confirm: "" } });
  const newPassword = useWatch({ control, name: "newPassword" });

  const onSubmit = handleSubmit(async ({ currentPassword, newPassword }) => {
    setFormError(null);
    try {
      await authApi.changePassword(currentPassword, newPassword);
      reset();
      await queryClient.invalidateQueries({ queryKey: ["sessions"] });
      toast.success("Password changed. Other devices were signed out.");
    } catch (error) {
      const message = applyServerErrors(error, setError, ["currentPassword", "newPassword"]);
      if (message?.includes("current password")) setError("currentPassword", { message });
      else setFormError(message);
    }
  });

  return (
    <Card>
      <CardHeader>
        <CardTitle>Change password</CardTitle>
        <CardDescription>You&apos;ll stay signed in here; other devices will be signed out.</CardDescription>
      </CardHeader>
      {formError && <Alert variant="error">{formError}</Alert>}
      <form method="post" onSubmit={onSubmit} noValidate className="flex max-w-md flex-col gap-4">
        <FormField id="currentPassword" label="Current password" error={errors.currentPassword?.message}>
          <PasswordInput autoComplete="current-password" {...describedBy("currentPassword", errors.currentPassword?.message)} {...register("currentPassword")} />
        </FormField>
        <FormField id="newPassword" label="New password" error={errors.newPassword?.message}>
          <PasswordInput autoComplete="new-password" {...describedBy("newPassword", errors.newPassword?.message)} {...register("newPassword")} />
          <PasswordStrength password={newPassword} />
        </FormField>
        <FormField id="confirm" label="Confirm new password" error={errors.confirm?.message}>
          <PasswordInput autoComplete="new-password" {...describedBy("confirm", errors.confirm?.message)} {...register("confirm")} />
        </FormField>
        <div>
          <Button type="submit" disabled={isSubmitting}>
            {isSubmitting ? "Saving..." : "Change password"}
          </Button>
        </div>
      </form>
    </Card>
  );
}
