"use client";

import { MessageSquareIcon } from "lucide-react";
import Link from "next/link";
import { NotificationBell } from "@/components/notifications/notification-bell";
import { Button } from "@/components/ui/button";
import { CountBadge } from "@/components/ui/count-badge";
import { useAuthStore } from "@/lib/auth/store";
import { useUnreadChats } from "@/lib/chat/hooks";

/** Messages and notifications, for signed-in people; both badges update live. */
export function HeaderInbox() {
  const signedIn = useAuthStore((state) => state.status === "authenticated");
  const unreadChats = useUnreadChats().data?.conversations ?? 0;
  if (!signedIn) return null;

  return (
    <>
      <Button variant="ghost" size="icon" asChild className="relative">
        <Link href="/messages" aria-label={unreadChats ? `Messages, ${unreadChats} unread` : "Messages"}>
          <MessageSquareIcon />
          <CountBadge count={unreadChats} />
        </Link>
      </Button>
      <NotificationBell />
    </>
  );
}
