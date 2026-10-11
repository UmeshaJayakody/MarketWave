"use client";

import { useQueryClient } from "@tanstack/react-query";
import { CalendarClockIcon, HeartIcon, LogOutIcon, MessageSquareIcon, SlidersHorizontalIcon, UserIcon } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { toast } from "sonner";
import { NotificationBell } from "@/components/notifications/notification-bell";
import { Avatar } from "@/components/ui/avatar";
import { Button } from "@/components/ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { errorMessage } from "@/lib/api/problem";
import { authApi } from "@/lib/auth/api";
import { useAuthStore } from "@/lib/auth/store";
import { useCustomerSite, useFeature } from "@/lib/sites/customer";

/**
 * In a dealer site's header: "Sign in", or the customer's notifications and account menu. Every
 * page it leads to is on the dealer's site. On the path fallback (MarketWave's address) it only
 * offers signing in on the dealer's own address.
 */
export function SiteAccount() {
  const site = useCustomerSite();
  const status = useAuthStore((state) => state.status);
  const user = useAuthStore((state) => state.user);
  const queryClient = useQueryClient();
  const router = useRouter();
  const preorders = useFeature("preorders");
  const chat = useFeature("chat");
  const saved = useFeature("saved");
  const notifications = useFeature("notifications");

  if (!site) return null;
  if (!site.here) {
    return <Button asChild variant="ghost" size="sm"><a href={`${site.url}/login`}>Sign in</a></Button>;
  }
  if (status === "loading") return <span aria-hidden className="h-9 w-16" />;
  if (status !== "authenticated" || !user) {
    return <Button asChild variant="ghost" size="sm"><Link href="/login">Sign in</Link></Button>;
  }

  const signOut = async () => {
    try {
      await authApi.logout();
      // The page may stay put: nothing of this customer's may stay in the cache.
      queryClient.clear();
      toast.success("Signed out");
      router.push("/");
    } catch (error) {
      toast.error(`Couldn't sign you out. ${errorMessage(error)}`);
    }
  };

  return (
    <span className="flex items-center gap-1">
      {notifications && <NotificationBell />}
      <DropdownMenu>
        <DropdownMenuTrigger className="rounded-pill" aria-label="Your account">
          <Avatar name={user.displayName} src={user.avatarUrl} className="size-9" />
        </DropdownMenuTrigger>
        <DropdownMenuContent align="end">
          <DropdownMenuLabel>
            <p className="font-medium">{user.displayName}</p>
            <p className="truncate text-xs text-muted-foreground">{user.email}</p>
          </DropdownMenuLabel>
          <DropdownMenuSeparator />
          <DropdownMenuItem asChild><Link href="/account"><UserIcon /> My account</Link></DropdownMenuItem>
          {preorders && <DropdownMenuItem asChild><Link href="/account/preorders"><CalendarClockIcon /> My pre-orders</Link></DropdownMenuItem>}
          {chat && <DropdownMenuItem asChild><Link href="/account/messages"><MessageSquareIcon /> Messages</Link></DropdownMenuItem>}
          {saved && <DropdownMenuItem asChild><Link href="/account/saved"><HeartIcon /> Saved vehicles</Link></DropdownMenuItem>}
          <DropdownMenuItem asChild><Link href="/account/settings"><SlidersHorizontalIcon /> Settings</Link></DropdownMenuItem>
          <DropdownMenuSeparator />
          <DropdownMenuItem onSelect={signOut}><LogOutIcon /> Sign out</DropdownMenuItem>
        </DropdownMenuContent>
      </DropdownMenu>
    </span>
  );
}
