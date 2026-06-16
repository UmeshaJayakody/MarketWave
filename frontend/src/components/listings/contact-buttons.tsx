"use client";

import { MessageCircleIcon, PhoneIcon } from "lucide-react";
import { useState } from "react";
import { Button } from "@/components/ui/button";
import { whatsappNumber } from "@/lib/listings/format";

/** The number stays hidden until the buyer asks for it. */
export function ContactButtons({ phone, country }: { phone: string | null; country: string }) {
  const [revealed, setRevealed] = useState(false);

  if (!phone) {
    return <p className="text-sm text-muted-foreground">The seller hasn&apos;t shared a phone number. Chat arrives soon.</p>;
  }

  return (
    <div className="grid gap-2">
      {revealed ? (
        <Button asChild size="lg">
          <a href={`tel:${phone.replace(/[^\d+]/g, "")}`}>
            <PhoneIcon /> {phone}
          </a>
        </Button>
      ) : (
        <Button size="lg" onClick={() => setRevealed(true)}>
          <PhoneIcon /> Show phone number
        </Button>
      )}
      <Button asChild size="lg" variant="outline">
        <a href={`https://wa.me/${whatsappNumber(phone, country)}`} target="_blank" rel="noopener noreferrer">
          <MessageCircleIcon /> WhatsApp
        </a>
      </Button>
    </div>
  );
}
