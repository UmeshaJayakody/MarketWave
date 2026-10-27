"use client";

import { BellIcon } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { Button } from "@/components/ui/button";
import { CountBadge } from "@/components/ui/count-badge";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { Skeleton } from "@/components/ui/skeleton";
import {
  useMarkAllNotificationsRead,
  useMarkNotificationRead,
  useNotificationFeed,
  useUnreadNotifications,
} from "@/lib/notifications/hooks";
import { NotificationRow } from "./notification-row";

/** The bell: unread count (kept live by pushes) and the latest few, loaded when opened. */
export function NotificationBell() {
  const router = useRouter();
  const [open, setOpen] = useState(false);
  const unread = useUnreadNotifications().data?.count ?? 0;
  const feed = useNotificationFeed(open);
  const markRead = useMarkNotificationRead();
  const markAllRead = useMarkAllNotificationsRead();
  const latest = feed.data?.pages[0]?.items.slice(0, 6) ?? [];

  return (
    <DropdownMenu open={open} onOpenChange={setOpen}>
      <DropdownMenuTrigger asChild>
        <Button variant="ghost" size="icon" className="relative" aria-label={unread ? `Notifications, ${unread} unread` : "Notifications"}>
          <BellIcon />
          <CountBadge count={unread} />
        </Button>
      </DropdownMenuTrigger>
      <DropdownMenuContent className="w-[min(24rem,calc(100vw-2rem))] p-0">
        <div className="flex items-center justify-between px-4 py-3">
          <p className="font-semibold">Notifications</p>
          {unread > 0 && (
            <Button variant="link" size="sm" className="h-auto p-0" onClick={() => markAllRead.mutate()}>
              Mark all as read
            </Button>
          )}
        </div>
        <DropdownMenuSeparator className="mx-0 my-0" />
        <div className="max-h-[min(28rem,70vh)] overflow-y-auto p-1">
          {feed.isPending ? (
            <div className="flex flex-col gap-3 p-3">
              {[0, 1, 2].map((i) => <Skeleton key={i} className="h-12" />)}
            </div>
          ) : feed.isError ? (
            <div className="flex flex-col items-center gap-2 px-3 py-8 text-center text-sm text-muted-foreground">
              <p>Couldn&apos;t load your notifications.</p>
              <Button variant="outline" size="sm" pending={feed.isFetching} onClick={() => void feed.refetch()}>Try again</Button>
            </div>
          ) : latest.length === 0 ? (
            <p className="px-3 py-8 text-center text-sm text-muted-foreground">You&apos;re all caught up.</p>
          ) : (
            latest.map((notification) => (
              <DropdownMenuItem
                key={notification.id}
                className="items-start p-3"
                onSelect={() => {
                  if (!notification.read) markRead.mutate(notification.id);
                  if (notification.link) router.push(notification.link);
                }}
              >
                <NotificationRow notification={notification} compact />
              </DropdownMenuItem>
            ))
          )}
        </div>
        <DropdownMenuSeparator className="mx-0 my-0" />
        <DropdownMenuItem asChild className="justify-center rounded-none p-3 font-medium">
          <Link href="/account/notifications">See all notifications</Link>
        </DropdownMenuItem>
      </DropdownMenuContent>
    </DropdownMenu>
  );
}
