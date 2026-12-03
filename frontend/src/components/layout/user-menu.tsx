"use client";

import { HeartIcon, LogOutIcon, ShieldIcon, StoreIcon, UserIcon } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { toast } from "sonner";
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
import { hasRole, useAuthStore } from "@/lib/auth/store";

export function UserMenu() {
  const router = useRouter();
  const status = useAuthStore((state) => state.status);
  const user = useAuthStore((state) => state.user);

  // Its place kept while the session is restored: an empty space, not a second logo in the header.
  if (status === "loading") return <span aria-hidden className="size-9" />;

  if (status === "anonymous" || !user) {
    return (
      <Button variant="ghost" size="sm" asChild className="hidden sm:inline-flex">
        <Link href="/login">Sign in</Link>
      </Button>
    );
  }

  const signOut = async () => {
    try {
      await authApi.logout();
      toast.success("Signed out");
      router.push("/");
    } catch (error) {
      toast.error(`Couldn't sign you out. ${errorMessage(error)}`);
    }
  };

  return (
    <DropdownMenu>
      <DropdownMenuTrigger className="rounded-pill" aria-label="Account menu">
        <Avatar name={user.displayName} src={user.avatarUrl} />
      </DropdownMenuTrigger>
      <DropdownMenuContent>
        <DropdownMenuLabel>
          <p className="font-medium">{user.displayName}</p>
          <p className="truncate text-xs text-muted-foreground">{user.email}</p>
        </DropdownMenuLabel>
        <DropdownMenuSeparator />
        <DropdownMenuItem asChild>
          <Link href="/account">
            <UserIcon /> My account
          </Link>
        </DropdownMenuItem>
        <DropdownMenuItem asChild>
          <Link href="/account/saved">
            <HeartIcon /> Saved ads
          </Link>
        </DropdownMenuItem>
        {hasRole(user, "SELLER") && (
          <DropdownMenuItem asChild>
            <Link href="/seller">
              <StoreIcon /> Seller dashboard
            </Link>
          </DropdownMenuItem>
        )}
        {(hasRole(user, "ADMIN") || hasRole(user, "MODERATOR")) && (
          <DropdownMenuItem asChild>
            <Link href="/admin">
              <ShieldIcon /> Admin
            </Link>
          </DropdownMenuItem>
        )}
        <DropdownMenuSeparator />
        <DropdownMenuItem onSelect={signOut}>
          <LogOutIcon /> Sign out
        </DropdownMenuItem>
      </DropdownMenuContent>
    </DropdownMenu>
  );
}
