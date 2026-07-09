"use client";

import { useQueryClient } from "@tanstack/react-query";
import { MessageSquareIcon, SendIcon } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage } from "@/lib/api/problem";
import { loginUrl } from "@/lib/auth/redirect";
import { useAuthStore } from "@/lib/auth/store";
import { chatApi } from "@/lib/chat/api";
import { chatKeys } from "@/lib/chat/cache";
import { useConversationForAd } from "@/lib/chat/hooks";
import { uuid } from "@/lib/uuid";

const QUICK_QUESTIONS = [
  "Is this vehicle still available?",
  "Is the price negotiable?",
  "Can I see it this weekend?",
  "Has it had any accidents?",
];

/** Message the seller from the ad page; continues the existing conversation if there is one. */
export function ChatButton({ adId, ownerId, adPath }: { adId: string; ownerId: string; adPath: string }) {
  const status = useAuthStore((state) => state.status);
  const userId = useAuthStore((state) => state.user?.id);
  const signedIn = status === "authenticated";
  const mine = userId === ownerId;
  const existing = useConversationForAd(adId, signedIn && !mine);

  if (status === "loading" || (signedIn && !mine && existing.isPending)) return <Skeleton className="h-10 w-full" />;
  if (mine) return null;
  if (!signedIn) {
    return (
      <Button asChild size="lg" variant="secondary">
        <Link href={loginUrl(adPath)}>
          <MessageSquareIcon /> Chat with seller
        </Link>
      </Button>
    );
  }
  if (existing.data) {
    return (
      <Button asChild size="lg" variant="secondary">
        <Link href={`/messages/${existing.data.id}`}>
          <MessageSquareIcon /> Continue chat
        </Link>
      </Button>
    );
  }
  return <StartChat adId={adId} />;
}

function StartChat({ adId }: { adId: string }) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const [open, setOpen] = useState(false);
  const [text, setText] = useState(QUICK_QUESTIONS[0]);
  const [sending, setSending] = useState(false);
  // One ID per message typed: a double click or retry sends it once.
  const [clientMessageId, setClientMessageId] = useState(uuid);

  const send = async () => {
    if (!text.trim()) return;
    setSending(true);
    try {
      const { conversation } = await chatApi.start(adId, text.trim(), clientMessageId);
      void queryClient.invalidateQueries({ queryKey: chatKeys.all });
      router.push(`/messages/${conversation.id}`);
    } catch (error) {
      toast.error(errorMessage(error));
      setSending(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild>
        <Button size="lg" variant="secondary">
          <MessageSquareIcon /> Chat with seller
        </Button>
      </DialogTrigger>
      <DialogContent>
        <DialogTitle>Message the seller</DialogTitle>
        <DialogDescription>They&apos;ll see it straight away, or get an email if they&apos;re away.</DialogDescription>
        <div className="flex flex-wrap gap-2">
          {QUICK_QUESTIONS.map((question) => (
            <button
              key={question}
              type="button"
              onClick={() => {
                setText(question);
                setClientMessageId(uuid());
              }}
              className="rounded-full border px-3 py-1 text-xs transition hover:border-primary hover:text-primary"
            >
              {question}
            </button>
          ))}
        </div>
        <Textarea
          aria-label="Your message"
          rows={4}
          maxLength={2000}
          value={text}
          onChange={(event) => {
            setText(event.target.value);
            setClientMessageId(uuid());
          }}
        />
        <Button onClick={send} disabled={sending || !text.trim()}>
          <SendIcon /> {sending ? "Sending..." : "Send message"}
        </Button>
      </DialogContent>
    </Dialog>
  );
}
