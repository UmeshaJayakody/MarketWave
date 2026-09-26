"use client";

import Link from "next/link";
import { useTheme } from "next-themes";
import { useState } from "react";
import { useForm, useWatch } from "react-hook-form";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Card, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { FormField } from "@/components/ui/form-field";
import { NativeSelect } from "@/components/ui/native-select";
import { OptionCard } from "@/components/ui/option-card";
import { errorMessage } from "@/lib/api/problem";
import { accountApi } from "@/lib/auth/api";
import { useAuthStore } from "@/lib/auth/store";
import type { UserSettings } from "@/lib/auth/types";

type Theme = UserSettings["theme"];

/**
 * Preferences that change something today: the theme (applied as soon as it is picked, and the
 * same one the header's switch changes) and promotional email. Language and currency stay
 * stored as they are until the site offers more than English and local prices.
 */
export function SettingsForm() {
  const user = useAuthStore((state) => state.user)!;
  const setUser = useAuthStore((state) => state.setUser);
  const { theme: activeTheme, setTheme } = useTheme();
  const [saving, setSaving] = useState(false);
  const { register, handleSubmit, reset, setValue, control, formState } = useForm<UserSettings>({
    // Start from the theme in use (the header switch may have changed it since it was saved).
    defaultValues: { ...user.settings, theme: (activeTheme as Theme | undefined) ?? user.settings.theme },
  });
  const theme = useWatch({ control, name: "theme" });

  const onSubmit = handleSubmit(async (settings) => {
    setSaving(true);
    try {
      const updated = await accountApi.updateSettings(settings);
      setUser(updated);
      reset(updated.settings);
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
        <CardDescription>How MarketWave looks, and what it sends you.</CardDescription>
      </CardHeader>
      <form method="post" onSubmit={onSubmit} className="flex flex-col gap-4">
        <FormField id="theme" label="Appearance" hint="Changes as soon as you pick it; save to keep it on your other devices." className="max-w-xs">
          <NativeSelect id="theme" value={theme}
            onChange={(event) => {
              const next = event.target.value as Theme;
              setValue("theme", next, { shouldDirty: true });
              setTheme(next);
            }}>
            <option value="system">Match this device</option>
            <option value="light">Light</option>
            <option value="dark">Dark</option>
          </NativeSelect>
        </FormField>
        <p className="rounded-lg border p-3 text-sm">
          <span className="block font-medium">Notifications</span>
          <span className="text-xs text-muted-foreground">
            Choose what reaches you in the app and by email on the{" "}
            <Link href="/account/notifications" className="font-medium text-primary hover:underline">notifications page</Link>.
          </span>
        </p>
        <OptionCard type="checkbox" label="News and offers" description="Occasional tips and promotions by email." {...register("marketingEmails")} />
        <div>
          <Button type="submit" pending={saving} disabled={!formState.isDirty}>
            Save settings
          </Button>
        </div>
      </form>
    </Card>
  );
}
