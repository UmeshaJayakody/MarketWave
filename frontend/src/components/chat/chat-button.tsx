"use client";

import { useQueryClient } from "@tanstack/react-query";
import { MessageSquareIcon, SendIcon } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { toast } from "sonner";
import { LogoLoader } from "@/components/layout/logo-loader";
import { Button } from "@/components/ui/button";
import { Chip, ChipGroup } from "@/components/ui/chip";
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage } from "@/lib/api/problem";
import { loginUrl } from "@/lib/auth/redirect";
import { useAuthStore } from "@/lib/auth/store";
import { chatApi } from "@/lib/chat/api";
import { chatKeys } from "@/lib/chat/cache";
import { useConversationForAd } from "@/lib/chat/hooks";
import { useCustomerSite, usePaths } from "@/lib/sites/customer";
import { uuid } from "@/lib/uuid";

const QUICK_QUESTIONS = [
  "Is this vehicle still available?",
  "Is the price negotiable?",
  "Can I see it this weekend?",
  "Has it had any accidents?",
];

/**
 * Message the seller from the ad page; continues the existing conversation if there is one.
 * `compact`: short labels, for the phone contact bar.
 */
export function ChatButton({ adId, ownerId, adPath, compact = false }: { adId: string; ownerId: string; adPath: string; compact?: boolean }) {
  const status = useAuthStore((state) => state.status);
  const userId = useAuthStore((state) => state.user?.id);
  const signedIn = status === "authenticated";
  const mine = userId === ownerId;
  const existing = useConversationForAd(adId, signedIn && !mine);
  const site = useCustomerSite();
  const paths = usePaths();

  if (status === "loading" || (signedIn && !mine && existing.isPending)) return <LogoLoader size="small" className={compact ? "h-11 w-24" : "h-10"} />;
  if (mine) return null;
  if (!signedIn) {
    return (
      <Button asChild size="lg" variant="secondary">
        <Link href={loginUrl(adPath)}>
          <MessageSquareIcon /> {compact ? "Sign in to chat" : site ? "Sign in to message us" : "Sign in to chat with the seller"}
        </Link>
      </Button>
    );
  }
  if (existing.data) {
    return (
      <Button asChild size="lg" variant="secondary">
        <Link href={paths.conversation(existing.data.id)}>
          <MessageSquareIcon /> {compact ? "Continue" : "Continue chat"}
        </Link>
      </Button>
    );
  }
  return <StartChat adId={adId} compact={compact} />;
}

function StartChat({ adId, compact }: { adId: string; compact: boolean }) {
  const router = useRouter();
  const site = useCustomerSite();
  const paths = usePaths();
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
      router.push(paths.conversation(conversation.id));
    } catch (error) {
      toast.error(errorMessage(error));
      setSending(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild>
        <Button size="lg" variant="secondary">
          <MessageSquareIcon /> {compact ? "Chat" : site ? "Message us" : "Chat with seller"}
        </Button>
      </DialogTrigger>
      <DialogContent>
        <DialogTitle>{site ? `Message ${site.name}` : "Message the seller"}</DialogTitle>
        <DialogDescription>They&apos;ll see it straight away, or get an email if they&apos;re away.</DialogDescription>
        <ChipGroup label="Quick questions">
          {QUICK_QUESTIONS.map((question) => (
            <Chip key={question} variant="choice" asChild>
              <button type="button" aria-pressed={text === question}
                onClick={() => {
                  setText(question);
                  setClientMessageId(uuid());
                }}>
                {question}
              </button>
            </Chip>
          ))}
        </ChipGroup>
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
        <Button onClick={send} pending={sending} disabled={!text.trim()}>
          <SendIcon /> Send message
        </Button>
      </DialogContent>
    </Dialog>
  );
}
