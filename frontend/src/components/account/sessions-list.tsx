"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { LaptopIcon, SmartphoneIcon } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Card, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { QueryState } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { StatusBadge } from "@/components/ui/status-badge";
import { errorMessage } from "@/lib/api/problem";
import { authApi } from "@/lib/auth/api";
import { describeUserAgent } from "@/lib/user-agent";

const dateTime = new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short" });

export function SessionsList() {
  const queryClient = useQueryClient();
  const sessions = useQuery({ queryKey: ["sessions"], queryFn: authApi.sessions });

  const end = async (id: string) => {
    try {
      await authApi.endSession(id);
      toast.success("Device signed out");
      await queryClient.invalidateQueries({ queryKey: ["sessions"] });
    } catch (error) {
      toast.error(errorMessage(error));
    }
  };

  return (
    <Card>
      <CardHeader>
        <CardTitle>Where you&apos;re signed in</CardTitle>
        <CardDescription>Sign out of any device you don&apos;t recognise, then change your password.</CardDescription>
      </CardHeader>
      <QueryState query={sessions} loading={<Skeleton className="h-24 w-full" />}>
        {(list) => (
          <ul className="divide-y">
            {list.map((session) => {
              const device = describeUserAgent(session.userAgent);
              const Icon = /iPhone|Android/.test(device) ? SmartphoneIcon : LaptopIcon;
              return (
                <li key={session.id} className="flex flex-wrap items-center gap-3 py-3">
                  <Icon className="size-5 text-muted-foreground" />
                  <div className="min-w-0 flex-1">
                    <p className="flex items-center gap-2 text-sm font-medium">
                      {device}
                      {session.current && <StatusBadge tone="live">This device</StatusBadge>}
                    </p>
                    <p className="text-xs text-muted-foreground">
                      {session.ipAddress ?? "Unknown location"} &middot; signed in {dateTime.format(new Date(session.startedAt))}
                      {" "}&middot; last active {dateTime.format(new Date(session.lastActiveAt))}
                    </p>
                  </div>
                  {!session.current && (
                    <ConfirmDialog trigger={<Button size="sm" variant="outline">Sign out</Button>}
                      title="Sign out this device?" confirmLabel="Sign out"
                      description={`${device} will need your password to get back in. If you don't recognise it, change your password too.`}
                      onConfirm={() => end(session.id)} />
                  )}
                </li>
              );
            })}
          </ul>
        )}
      </QueryState>
    </Card>
  );
}
