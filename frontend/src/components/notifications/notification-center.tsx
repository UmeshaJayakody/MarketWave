"use client";

import { BellIcon } from "lucide-react";
import { useRouter } from "next/navigation";
import { Button } from "@/components/ui/button";
import { Card, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import {
  useMarkAllNotificationsRead,
  useMarkNotificationRead,
  useNotificationFeed,
  useUnreadNotifications,
} from "@/lib/notifications/hooks";
import { cn } from "@/lib/utils";
import { NotificationRow } from "./notification-row";

/** Everything from the last 90 days, newest first. */
export function NotificationCenter() {
  const router = useRouter();
  const feed = useNotificationFeed();
  const unread = useUnreadNotifications().data?.count ?? 0;
  const markRead = useMarkNotificationRead();
  const markAllRead = useMarkAllNotificationsRead();
  const items = feed.data?.pages.flatMap((page) => page.items) ?? [];

  return (
    <Card className="gap-0 p-0">
      <CardHeader className="flex-row items-center justify-between gap-4 p-6">
        <div>
          <CardTitle>Notifications</CardTitle>
          <CardDescription>{unread > 0 ? `${unread} unread` : "You're all caught up."}</CardDescription>
        </div>
        {unread > 0 && (
          <Button variant="outline" size="sm" onClick={() => markAllRead.mutate()} disabled={markAllRead.isPending}>
            Mark all as read
          </Button>
        )}
      </CardHeader>
      {feed.isPending ? (
        <div className="flex flex-col gap-3 px-6 pb-6">
          {[0, 1, 2, 3].map((i) => <Skeleton key={i} className="h-14" />)}
        </div>
      ) : items.length === 0 ? (
        <div className="flex flex-col items-center gap-2 px-6 pb-10 pt-4 text-center text-sm text-muted-foreground">
          <BellIcon className="size-8" />
          <p>When your ads are approved, or new vehicles match a saved search, you&apos;ll see it here.</p>
        </div>
      ) : (
        <ul className="divide-y border-t">
          {items.map((notification) => (
            <li key={notification.id}>
              <button
                type="button"
                className={cn("w-full px-6 py-4 transition hover:bg-muted/50", !notification.read && "bg-primary/5")}
                onClick={() => {
                  if (!notification.read) markRead.mutate(notification.id);
                  if (notification.link) router.push(notification.link);
                }}
              >
                <NotificationRow notification={notification} />
              </button>
            </li>
          ))}
        </ul>
      )}
      {feed.hasNextPage && (
        <div className="border-t p-4 text-center">
          <Button variant="ghost" onClick={() => feed.fetchNextPage()} disabled={feed.isFetchingNextPage}>
            {feed.isFetchingNextPage ? "Loading..." : "Show older"}
          </Button>
        </div>
      )}
    </Card>
  );
}
