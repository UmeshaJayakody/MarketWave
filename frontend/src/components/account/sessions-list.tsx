"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { LaptopIcon, SmartphoneIcon } from "lucide-react";
import { toast } from "sonner";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage } from "@/lib/api/problem";
import { authApi } from "@/lib/auth/api";
import { describeUserAgent } from "@/lib/user-agent";

const dateTime = new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short" });

export function SessionsList() {
  const queryClient = useQueryClient();
  const sessions = useQuery({ queryKey: ["sessions"], queryFn: authApi.sessions });
  const endSession = useMutation({
    mutationFn: authApi.endSession,
    onSuccess: () => {
      toast.success("Device signed out");
      return queryClient.invalidateQueries({ queryKey: ["sessions"] });
    },
    onError: (error) => toast.error(errorMessage(error)),
  });

  return (
    <Card>
      <CardHeader>
        <CardTitle>Where you&apos;re signed in</CardTitle>
        <CardDescription>Sign out of any device you don&apos;t recognise, then change your password.</CardDescription>
      </CardHeader>
      {sessions.isPending && <Skeleton className="h-24 w-full" />}
      {sessions.isError && <p className="text-sm text-destructive">{errorMessage(sessions.error)}</p>}
      {sessions.data && (
        <ul className="divide-y">
          {sessions.data.map((session) => {
            const device = describeUserAgent(session.userAgent);
            const Icon = /iPhone|Android/.test(device) ? SmartphoneIcon : LaptopIcon;
            return (
              <li key={session.id} className="flex flex-wrap items-center gap-3 py-3">
                <Icon className="size-5 text-muted-foreground" />
                <div className="min-w-0 flex-1">
                  <p className="flex items-center gap-2 text-sm font-medium">
                    {device}
                    {session.current && <Badge variant="success">This device</Badge>}
                  </p>
                  <p className="text-xs text-muted-foreground">
                    {session.ipAddress ?? "Unknown location"} &middot; signed in {dateTime.format(new Date(session.startedAt))}
                    {" "}&middot; last active {dateTime.format(new Date(session.lastActiveAt))}
                  </p>
                </div>
                {!session.current && (
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={endSession.isPending}
                    onClick={() => endSession.mutate(session.id)}
                  >
                    Sign out
                  </Button>
                )}
              </li>
            );
          })}
        </ul>
      )}
    </Card>
  );
}
