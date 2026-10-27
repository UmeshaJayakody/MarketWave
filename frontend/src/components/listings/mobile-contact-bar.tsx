"use client";

import { PhoneIcon } from "lucide-react";
import { ChatButton } from "@/components/chat/chat-button";
import { Button } from "@/components/ui/button";
import { Price } from "@/components/ui/price";

/**
 * Phones: the price and the two ways to reach the seller, always at hand at the bottom of the
 * screen while the visitor reads the ad. Hidden from lg up, where the price column stays in view.
 */
export function MobileContactBar({ price, currency, phone, chat }: {
  price: number;
  currency: string;
  phone: string | null;
  chat: { adId: string; ownerId: string; adPath: string } | null;
}) {
  if (!phone && !chat) return null;
  return (
    <div role="region" aria-label="Contact the seller"
      className="fixed inset-x-0 bottom-0 z-30 border-t bg-background/95 px-4 pt-3 pb-[max(0.75rem,env(safe-area-inset-bottom))] shadow-overlay backdrop-blur-md lg:hidden">
      <div className="mx-auto flex max-w-xl items-center gap-3">
        <Price amount={price} currency={currency} size="md" className="min-w-0 flex-1 truncate" />
        {phone && (
          <Button asChild variant="outline" className="shrink-0">
            <a href={`tel:${phone.replace(/[^\d+]/g, "")}`}><PhoneIcon /> Call</a>
          </Button>
        )}
        {chat && <div className="shrink-0 [&_[data-slot=button]]:h-11 [&_[data-slot=button]]:px-4 [&_[data-slot=button]]:text-sm">
          <ChatButton {...chat} compact />
        </div>}
      </div>
    </div>
  );
}
