"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowUpIcon, HistoryIcon, MessageSquarePlusIcon, SquareIcon, Trash2Icon } from "lucide-react";
import { useEffect, useRef, useState, type FormEvent, type KeyboardEvent, type MouseEvent } from "react";
import { toast } from "sonner";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { QueryState } from "@/components/ui/query-state";
import { RelativeTime } from "@/components/ui/relative-time";
import { Sheet, SheetContent, SheetDescription, SheetTitle } from "@/components/ui/sheet";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage } from "@/lib/api/problem";
import { assistantApi, assistantKeys } from "@/lib/assistant/api";
import { MAX_QUESTION, useAssistant } from "@/lib/assistant/store";
import type { ChatMessage } from "@/lib/assistant/types";
import { useAuthStore } from "@/lib/auth/store";
import { cn } from "@/lib/utils";
import { AnswerText } from "./answer-text";
import { AssistantCards } from "./assistant-cards";
import { AssistantLogo } from "./assistant-logo";

const SUGGESTIONS = [
  "Find a diesel van under 25 million near Kandy",
  "How do free ads and ad slots work?",
  "Find an EV charging station in Colombo",
  "Rent a car with a driver in Galle",
];
const MINE = ["Where's my pre-order?", "How are my ads doing?"];

/**
 * Ask MarketWave: the header's button and the chat it opens, a panel on the right (the whole
 * screen on phones). The chat stays as it was across pages; a link in it closes the panel.
 */
export function AssistantButton() {
  const open = useAssistant((state) => state.open);
  const setOpen = useAssistant((state) => state.setOpen);

  useEffect(() => {
    void useAssistant.persist.rehydrate();
  }, []);

  return (
    <>
      <Button variant="ghost" size="icon" aria-label="Ask MarketWave" title="Ask MarketWave" onClick={() => setOpen(true)}>
        <AssistantLogo size={26} />
      </Button>
      <Sheet open={open} onOpenChange={setOpen}>
        <SheetContent className="w-full max-w-none gap-0 p-0 sm:max-w-md">
          <AssistantPanel />
        </SheetContent>
      </Sheet>
    </>
  );
}

function AssistantPanel() {
  const user = useAuthStore((state) => state.user);
  const messages = useAssistant((state) => state.messages);
  const busy = useAssistant((state) => state.busy);
  const newChat = useAssistant((state) => state.newChat);
  const setOpen = useAssistant((state) => state.setOpen);
  const [view, setView] = useState<"chat" | "history">("chat");
  const status = useQuery({ queryKey: [...assistantKeys.status, user?.id ?? "anonymous"], queryFn: assistantApi.status, staleTime: 60_000 });
  const scroller = useRef<HTMLDivElement>(null);

  // Follow the answer as it's written, unless the visitor has scrolled up to read.
  useEffect(() => {
    const box = scroller.current;
    if (box && box.scrollHeight - box.scrollTop - box.clientHeight < 160) box.scrollTop = box.scrollHeight;
  }, [messages]);

  // A link in the chat leads to its page: the panel steps aside (the chat is kept).
  const closeOnLink = (event: MouseEvent<HTMLElement>) => {
    if ((event.target as HTMLElement).closest("a")) setOpen(false);
  };

  return (
    <div className="flex h-full min-h-0 flex-col">
      <header className="flex items-center gap-2 border-b px-4 py-3 pr-12">
        <AssistantLogo size={30} />
        <div className="min-w-0 flex-1">
          <SheetTitle className="text-base">Ask MarketWave</SheetTitle>
          <SheetDescription className="text-xs">Answers from MarketWave&apos;s ads, help and guides.</SheetDescription>
        </div>
        {user && (
          <Button variant="ghost" size="icon" className="size-9" aria-label={view === "history" ? "Back to the chat" : "Past chats"}
            aria-pressed={view === "history"} title="Past chats" onClick={() => setView(view === "history" ? "chat" : "history")}>
            <HistoryIcon />
          </Button>
        )}
        {messages.length > 0 && view === "chat" && (
          <Button variant="ghost" size="icon" className="size-9" aria-label="New chat" title="New chat" onClick={newChat}>
            <MessageSquarePlusIcon />
          </Button>
        )}
      </header>

      <div ref={scroller} className="min-h-0 flex-1 overflow-y-auto px-4 py-4" onClick={closeOnLink}>
        {view === "history" ? (
          <PastChats onOpened={() => setView("chat")} />
        ) : messages.length === 0 ? (
          <Welcome signedIn={Boolean(user)} name={user?.firstName} />
        ) : (
          <ol aria-label="Chat" aria-live="polite" aria-busy={busy || undefined} className="flex flex-col gap-5">
            {messages.map((message) => <Message key={message.id} message={message} />)}
          </ol>
        )}
      </div>

      {view === "chat" && <Composer offline={status.data ? !status.data.available : false} />}
    </div>
  );
}

function Welcome({ signedIn, name }: { signedIn: boolean; name?: string }) {
  const ask = useAssistant((state) => state.ask);
  const suggestions = signedIn ? [...MINE, ...SUGGESTIONS.slice(0, 3)] : SUGGESTIONS;
  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-col gap-1.5">
        <AssistantLogo size={56} className="mb-2" />
        <p className="text-lg font-semibold">{name ? `Hi ${name}, what are you looking for?` : "What are you looking for?"}</p>
        <p className="text-sm text-muted-foreground">
          Ask about vehicles for sale, prices, dealers, stations, rentals and trips, or how anything on MarketWave works.
          {signedIn ? " I can also tell you where your pre-orders, ads and bookings stand." : " Sign in to ask about your own pre-orders, ads and bookings."}
        </p>
      </div>
      <ul className="flex flex-col gap-2">
        {suggestions.map((suggestion) => (
          <li key={suggestion}>
            <button type="button" onClick={() => void ask(suggestion)}
              className="w-full border px-3 py-2.5 text-left text-sm transition-colors hover:border-foreground/40 hover:bg-subtle">
              {suggestion}
            </button>
          </li>
        ))}
      </ul>
    </div>
  );
}

function Message({ message }: { message: ChatMessage }) {
  if (message.role === "user") {
    return (
      <li className="ml-auto max-w-[85%] bg-subtle px-3.5 py-2.5 text-sm whitespace-pre-wrap">
        <span className="sr-only">You: </span>{message.text}
      </li>
    );
  }
  const writing = message.state === "streaming" && !message.text && message.cards.length === 0;
  return (
    <li className="flex flex-col gap-3">
      <span className="sr-only">MarketWave: </span>
      {message.state === "offline" && (
        <span className="caps w-fit bg-subtle px-2 py-0.5 text-[0.6rem] text-muted-foreground">Search and help only</span>
      )}
      {writing && (
        <span role="status" className="py-1">
          <AssistantLogo size={34} thinking />
          <span className="sr-only">Writing the answer</span>
        </span>
      )}
      {message.text && <AnswerText text={message.text} className={cn(message.state === "failed" && "text-muted-foreground")} />}
      {message.cards.map((card, index) => <AssistantCards key={index} card={card} />)}
    </li>
  );
}

function Composer({ offline }: { offline: boolean }) {
  const ask = useAssistant((state) => state.ask);
  const stop = useAssistant((state) => state.stop);
  const busy = useAssistant((state) => state.busy);
  const refusal = useAssistant((state) => state.refusal);
  const remaining = useAssistant((state) => state.remainingToday);
  const [question, setQuestion] = useState("");
  const input = useRef<HTMLTextAreaElement>(null);

  useEffect(() => {
    input.current?.focus();
  }, []);

  const send = (event?: FormEvent) => {
    event?.preventDefault();
    if (busy || !question.trim()) return;
    void ask(question);
    setQuestion("");
  };
  const onKey = (event: KeyboardEvent<HTMLTextAreaElement>) => {
    if (event.key === "Enter" && !event.shiftKey && !event.nativeEvent.isComposing) send(event);
  };

  return (
    <form onSubmit={send} className="flex flex-col gap-2 border-t px-4 pt-3 pb-4">
      {refusal && <Alert variant="error" className="text-sm">{refusal}</Alert>}
      {offline && !refusal && (
        <p className="text-xs text-muted-foreground">The assistant is resting just now: answers come from the search and the help.</p>
      )}
      <div className="flex items-end gap-2">
        <label htmlFor="assistant-question" className="sr-only">Your question</label>
        <Textarea id="assistant-question" ref={input} value={question} rows={2} maxLength={MAX_QUESTION}
          onChange={(event) => setQuestion(event.target.value)} onKeyDown={onKey}
          placeholder="Ask about vehicles, prices or MarketWave…" className="max-h-40 min-h-11 resize-none" />
        {busy ? (
          <Button type="button" variant="outline" size="icon" aria-label="Stop the answer" onClick={stop}><SquareIcon /></Button>
        ) : (
          <Button type="submit" size="icon" aria-label="Send" disabled={!question.trim()}><ArrowUpIcon /></Button>
        )}
      </div>
      <p className="flex justify-between gap-2 text-[0.7rem] text-muted-foreground">
        <span>AI can be wrong: check the ad and the papers.</span>
        {remaining != null && remaining <= 5 && <span className="tabular-nums">{remaining} left today</span>}
      </p>
    </form>
  );
}

function PastChats({ onOpened }: { onOpened: () => void }) {
  const openChat = useAssistant((state) => state.openChat);
  const current = useAssistant((state) => state.conversationId);
  const newChat = useAssistant((state) => state.newChat);
  const queryClient = useQueryClient();
  const history = useQuery({ queryKey: assistantKeys.history, queryFn: assistantApi.history });
  const remove = useMutation({
    mutationFn: assistantApi.remove,
    onSuccess: (_, id) => {
      if (id === current) newChat();
      void queryClient.invalidateQueries({ queryKey: assistantKeys.history });
    },
    onError: (error) => toast.error(errorMessage(error)),
  });
  const open = async (id: string) => {
    try {
      await openChat(id);
      onOpened();
    } catch (error) {
      toast.error(errorMessage(error));
    }
  };

  return (
    <QueryState query={history} isEmpty={(chats) => chats.length === 0}
      empty={<p className="text-sm text-muted-foreground">No past chats yet. They&apos;re kept for 90 days.</p>}>
      {(chats) => (
        <ul aria-label="Past chats" className="flex flex-col divide-y border">
          {chats.map((chat) => (
            <li key={chat.id} className="flex items-center gap-2 pr-1">
              <button type="button" onClick={() => void open(chat.id)}
                className={cn("flex min-w-0 flex-1 flex-col px-3 py-2.5 text-left hover:bg-subtle", chat.id === current && "bg-subtle")}>
                <span className="line-clamp-1 text-sm font-medium">{chat.title}</span>
                <span className="text-xs text-muted-foreground"><RelativeTime iso={chat.updatedAt} /></span>
              </button>
              <Button variant="ghost" size="icon" className="size-8" aria-label={`Delete "${chat.title}"`}
                pending={remove.isPending && remove.variables === chat.id} onClick={() => remove.mutate(chat.id)}>
                <Trash2Icon />
              </Button>
            </li>
          ))}
        </ul>
      )}
    </QueryState>
  );
}
