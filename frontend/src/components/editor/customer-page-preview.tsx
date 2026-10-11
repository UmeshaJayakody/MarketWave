"use client";

import { CalendarClockIcon, HeartIcon, MessageSquareIcon } from "lucide-react";
import { AuthHeading } from "@/components/auth/auth-heading";
import { SiteAccountHeader, SiteAccountNav } from "@/components/sites/site-account-area";
import { SiteAuthShell } from "@/components/sites/site-auth-shell";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { useFeature } from "@/lib/sites/customer";
import type { CustomerPage } from "./editor-store";

/**
 * A customer page as the dealer's visitors will see it, in the site's frame and theme, with
 * the dealer's photo and words. The forms are for show: nothing here signs anyone in.
 */
export function CustomerPagePreview({ page }: { page: CustomerPage }) {
  if (page === "area") return <AccountPreview />;
  return (
    <SiteAuthShell kind={page}>
      {page === "signIn" ? (
        <FormPreview title="Sign in" line="New here? Create an account" fields={["Email", "Password"]} action="Sign in" />
      ) : (
        <FormPreview title="Create account" line="Already have one? Sign in"
          fields={["First name", "Email", "Password", "Phone (optional)"]} action="Create account" />
      )}
    </SiteAuthShell>
  );
}

function FormPreview({ title, line, fields, action }: { title: string; line: string; fields: string[]; action: string }) {
  return (
    <div className="flex flex-col gap-6" aria-hidden>
      <AuthHeading title={title}>{line}</AuthHeading>
      <div className="flex flex-col gap-4">
        {fields.map((field) => (
          <div key={field} className="flex flex-col gap-1.5">
            <Label>{field}</Label>
            <Input readOnly tabIndex={-1} />
          </div>
        ))}
        <Button size="lg" tabIndex={-1} className="mt-1">{action}</Button>
      </div>
    </div>
  );
}

/** The account's overview with example numbers. */
function AccountPreview() {
  const tiles = [
    useFeature("preorders") && { label: "Pre-orders on their way", value: 2, icon: CalendarClockIcon },
    useFeature("chat") && { label: "Conversations with new messages", value: 1, icon: MessageSquareIcon },
    useFeature("saved") && { label: "Saved vehicles", value: 5, icon: HeartIcon },
  ].filter((tile) => tile !== false);
  return (
    <div className="mx-auto grid max-w-6xl gap-8 px-4 pt-8 pb-16 @3xl:grid-cols-[220px_minmax(0,1fr)] @3xl:gap-12 @3xl:px-8 @3xl:pt-12">
      <aside className="flex min-w-0 flex-col gap-6">
        <SiteAccountHeader />
        <SiteAccountNav />
      </aside>
      <div className="flex flex-col gap-6">
        <p className="text-lg">Hello, Hiruni.</p>
        <ul className="grid gap-4 @xl:grid-cols-3">
          {tiles.map(({ label, value, icon: Icon }) => (
            <li key={label} className="flex flex-col gap-3 rounded-lg border bg-card p-5">
              <Icon className="size-5 text-primary-text" />
              <span className="font-mono text-3xl font-semibold tabular-nums">{value}</span>
              <span className="text-sm text-muted-foreground">{label}</span>
            </li>
          ))}
        </ul>
      </div>
    </div>
  );
}
