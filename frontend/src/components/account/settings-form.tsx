"use client";

import Link from "next/link";
import { useTheme } from "next-themes";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Card, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { FormField } from "@/components/ui/form-field";
import { NativeSelect } from "@/components/ui/native-select";
import { errorMessage } from "@/lib/api/problem";
import { accountApi } from "@/lib/auth/api";
import { useAuthStore } from "@/lib/auth/store";
import type { UserSettings } from "@/lib/auth/types";

const CURRENCIES = ["LKR", "INR", "AED", "AUD", "GBP", "USD"];

function Toggle({ label, description, ...props }: { label: string; description: string } & React.ComponentProps<"input">) {
  return (
    <label className="flex items-start justify-between gap-4 rounded-lg border p-3">
      <span>
        <span className="block text-sm font-medium">{label}</span>
        <span className="block text-xs text-muted-foreground">{description}</span>
      </span>
      <input type="checkbox" className="mt-1 size-4 accent-[var(--primary)]" {...props} />
    </label>
  );
}

export function SettingsForm() {
  const user = useAuthStore((state) => state.user)!;
  const setUser = useAuthStore((state) => state.setUser);
  const { setTheme } = useTheme();
  const [saving, setSaving] = useState(false);
  const { register, handleSubmit, reset, formState } = useForm<UserSettings>({ defaultValues: user.settings });

  const onSubmit = handleSubmit(async (settings) => {
    setSaving(true);
    try {
      const updated = await accountApi.updateSettings(settings);
      setUser(updated);
      reset(updated.settings);
      setTheme(updated.settings.theme);
      toast.success("Settings saved");
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setSaving(false);
    }
  });

  return (
    <Card>
      <CardHeader>
        <CardTitle>Preferences</CardTitle>
        <CardDescription>How MarketWave looks and talks to you.</CardDescription>
      </CardHeader>
      <form onSubmit={onSubmit} className="flex flex-col gap-4">
        <div className="grid gap-4 sm:grid-cols-3">
          <FormField id="language" label="Language">
            <NativeSelect id="language" {...register("language")}>
              <option value="en">English</option>
              <option value="si">සිංහල (Sinhala)</option>
              <option value="ta">தமிழ் (Tamil)</option>
            </NativeSelect>
          </FormField>
          <FormField id="currency" label="Currency">
            <NativeSelect id="currency" {...register("currency")}>
              {CURRENCIES.map((currency) => (
                <option key={currency}>{currency}</option>
              ))}
            </NativeSelect>
          </FormField>
          <FormField id="theme" label="Theme">
            <NativeSelect id="theme" {...register("theme")}>
              <option value="system">Match device</option>
              <option value="light">Light</option>
              <option value="dark">Dark</option>
            </NativeSelect>
          </FormField>
        </div>
        <p className="rounded-lg border p-3 text-sm">
          <span className="block font-medium">Notifications</span>
          <span className="text-xs text-muted-foreground">
            Choose what reaches you in the app and by email on the{" "}
            <Link href="/account/notifications" className="font-medium text-primary hover:underline">notifications page</Link>.
          </span>
        </p>
        <Toggle label="News and offers" description="Occasional tips and promotions" {...register("marketingEmails")} />
        <div>
          <Button type="submit" disabled={saving || !formState.isDirty}>
            {saving ? "Saving..." : "Save settings"}
          </Button>
        </div>
      </form>
    </Card>
  );
}
