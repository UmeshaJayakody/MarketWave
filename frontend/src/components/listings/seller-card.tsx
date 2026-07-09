import { BadgeCheckIcon, MapPinIcon } from "lucide-react";
import { ChatButton } from "@/components/chat/chat-button";
import { Avatar } from "@/components/ui/avatar";
import { Card } from "@/components/ui/card";
import type { Seller } from "@/lib/listings/types";
import { ContactButtons } from "./contact-buttons";

/**
 * Who is selling, and ways to reach them. Seller details come from identity-service through
 * listing-service; when that call is unavailable (circuit open) the ad still renders without
 * them. {@code chat} is null for ads that can no longer be asked about (sold).
 */
export function SellerCard({ seller, phone, country, chat }: {
  seller: Seller | null;
  phone: string | null;
  country: string;
  chat: { adId: string; ownerId: string; adPath: string } | null;
}) {
  return (
    <Card className="gap-5">
      {seller ? (
        <div className="flex items-center gap-3">
          <Avatar name={seller.displayName} src={seller.avatarUrl} className="size-12 text-base" />
          <div className="min-w-0">
            <p className="flex items-center gap-1 font-semibold">
              <span className="truncate">{seller.displayName}</span>
              {seller.emailVerified && <BadgeCheckIcon className="size-4 shrink-0 text-primary" aria-label="Verified seller" />}
            </p>
            <p className="text-sm text-muted-foreground">
              Member since {new Date(seller.memberSince).toLocaleDateString("en", { month: "short", year: "numeric", timeZone: "UTC" })}
            </p>
            {seller.city && (
              <p className="flex items-center gap-1 text-sm text-muted-foreground">
                <MapPinIcon className="size-3.5" /> {seller.city}
              </p>
            )}
          </div>
        </div>
      ) : (
        <p className="text-sm text-muted-foreground">Seller details are temporarily unavailable.</p>
      )}
      <div className="grid gap-2">
        {chat && <ChatButton {...chat} />}
        <ContactButtons phone={phone} country={country} />
      </div>
    </Card>
  );
}
