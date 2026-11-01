"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { Card, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { QueryState } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage } from "@/lib/api/problem";
import { notificationsApi } from "@/lib/notifications/api";
import { notificationKeys, useNotificationPreferences } from "@/lib/notifications/hooks";
import type { NotificationCategory, NotificationPreference } from "@/lib/notifications/types";
import { useCustomerSite } from "@/lib/sites/customer";
import type { SiteFeature } from "@/lib/sites/types";

const CATEGORIES: Record<NotificationCategory, { label: string; description: string }> = {
  LISTINGS: { label: "Your ads", description: "Approved, needs changes, expired or removed" },
  SAVED_SEARCHES: { label: "Saved search alerts", description: "New vehicles that match. Emails come as a digest." },
  MESSAGES: { label: "Messages", description: "Emails about messages that arrive while you're away" },
  AUCTIONS: { label: "Auctions", description: "Outbid, won, and how your own auctions ended" },
  RESERVATIONS: { label: "Pre-orders", description: "Registrations, each stage your vehicle reaches, deposits and messages" },
  WANTED: { label: "Wanted requests", description: "Vehicles that fit what you're looking for, and sellers' offers" },
  RENTALS: { label: "Rentals", description: "Requests for your vehicles, answers to your requests, deposits and reviews" },
  TRIPS: { label: "Trips", description: "Trip requests for your buses, operators' prices for your trips, and reviews" },
  STATIONS: { label: "Stations", description: "Your station's approval, bookings and reviews, and answers to your bookings" },
  PAYMENTS: { label: "Payments", description: "Receipts and failed payments, always sent" },
  ACCOUNT: { label: "Account", description: "News about your account, in the app only" },
};

function Switch({ checked, disabled, label, onChange }: { checked: boolean; disabled: boolean; label: string; onChange: (value: boolean) => void }) {
  return (
    <input
      type="checkbox"
      role="switch"
      aria-label={label}
      checked={checked}
      disabled={disabled}
      onChange={(event) => onChange(event.target.checked)}
      className="size-4 accent-[var(--primary)] disabled:opacity-40"
    />
  );
}

/** What a dealer website's customer hears about: their pre-orders, messages and account. */
const CUSTOMER_CATEGORIES: { category: NotificationCategory; feature?: SiteFeature }[] = [
  { category: "RESERVATIONS", feature: "preorders" },
  { category: "MESSAGES", feature: "chat" },
  { category: "ACCOUNT" },
];

/** Per category, in the app and by email. Changes save as soon as they are made. */
export function NotificationPreferences() {
  const queryClient = useQueryClient();
  const site = useCustomerSite();
  const shown = (category: NotificationCategory) => !site || CUSTOMER_CATEGORIES.some((entry) =>
    entry.category === category && (!entry.feature || site.features[entry.feature] !== false));
  const query = useNotificationPreferences();
  const save = useMutation({
    mutationFn: (preference: NotificationPreference) =>
      notificationsApi.updatePreferences([{ category: preference.category, inApp: preference.inApp, email: preference.email }]),
    onMutate: (preference) => {
      const previous = queryClient.getQueryData<NotificationPreference[]>(notificationKeys.preferences);
      queryClient.setQueryData<NotificationPreference[]>(notificationKeys.preferences, (current) =>
        current?.map((item) => (item.category === preference.category ? preference : item)),
      );
      return { previous };
    },
    onError: (error, _preference, context) => {
      queryClient.setQueryData(notificationKeys.preferences, context?.previous);
      toast.error(errorMessage(error));
    },
    onSuccess: (saved) => queryClient.setQueryData(notificationKeys.preferences, saved),
  });

  return (
    <Card className="gap-4">
      <CardHeader>
        <CardTitle>How we reach you</CardTitle>
        <CardDescription>Security emails (password resets, new sign-ins) are always sent.</CardDescription>
      </CardHeader>
      <QueryState query={query} loading={<Skeleton className="h-40" />}>
        {(preferences) => (
          <table className="w-full text-sm">
            <thead>
              <tr className="caps border-y bg-subtle text-left text-muted-foreground">
                <th scope="col" className="px-3 py-2.5 font-bold">About</th>
                <th scope="col" className="w-20 py-2.5 text-center font-bold">In app</th>
                <th scope="col" className="w-20 py-2.5 text-center font-bold">Email</th>
              </tr>
            </thead>
            <tbody className="divide-y">
              {preferences.filter((preference) => shown(preference.category)).map((preference) => {
                const { label, description } = CATEGORIES[preference.category];
                return (
                  <tr key={preference.category}>
                    <td className="px-3 py-3">
                      <span className="block font-medium">{label}</span>
                      <span className="block text-xs text-muted-foreground">{description}</span>
                    </td>
                    <td className="text-center">
                      <Switch label={`${label} in the app`} checked={preference.inApp} disabled={!preference.inAppAdjustable}
                        onChange={(inApp) => save.mutate({ ...preference, inApp })} />
                    </td>
                    <td className="text-center">
                      <Switch label={`${label} by email`} checked={preference.email} disabled={!preference.emailAdjustable}
                        onChange={(email) => save.mutate({ ...preference, email })} />
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        )}
      </QueryState>
    </Card>
  );
}
