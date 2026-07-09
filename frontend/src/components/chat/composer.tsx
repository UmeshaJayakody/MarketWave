"use client";

import { SendIcon } from "lucide-react";
import { useRef, useState, type KeyboardEvent } from "react";
import { Button } from "@/components/ui/button";
import { realtime } from "@/lib/realtime/connection";

const MAX = 2000;
const TYPING_EVERY_MS = 3_000;

/** Enter sends, Shift+Enter starts a new line. Tells the other side you are typing (at most every 3 s). */
export function Composer({ conversationId, onSend }: { conversationId: string; onSend: (body: string) => void }) {
  const [text, setText] = useState("");
  const lastTyping = useRef(0);
  const input = useRef<HTMLTextAreaElement>(null);

  const send = () => {
    const body = text.trim();
    if (!body) return;
    onSend(body);
    setText("");
    lastTyping.current = 0;
    input.current?.focus();
  };

  const onKeyDown = (event: KeyboardEvent<HTMLTextAreaElement>) => {
    if (event.key === "Enter" && !event.shiftKey && !event.nativeEvent.isComposing) {
      event.preventDefault();
      send();
    }
  };

  return (
    <form
      className="flex items-end gap-2 border-t p-3"
      onSubmit={(event) => {
        event.preventDefault();
        send();
      }}
    >
      <div className="relative flex-1">
        <textarea
          ref={input}
          aria-label="Message"
          placeholder="Write a message"
          rows={1}
          maxLength={MAX}
          value={text}
          onKeyDown={onKeyDown}
          onChange={(event) => {
            setText(event.target.value);
            const now = Date.now();
            if (event.target.value && now - lastTyping.current > TYPING_EVERY_MS) {
              lastTyping.current = now;
              realtime.publish("/app/typing", { conversationId });
            }
          }}
          className="field-sizing-content max-h-36 min-h-10 w-full resize-none rounded-lg border bg-background px-3 py-2 text-sm outline-none focus-visible:border-ring focus-visible:ring-[3px] focus-visible:ring-ring/50"
        />
        {text.length > MAX - 200 && (
          <span className="absolute right-2 bottom-1 text-[10px] text-muted-foreground">{MAX - text.length}</span>
        )}
      </div>
      <Button type="submit" size="icon" aria-label="Send" disabled={!text.trim()}>
        <SendIcon />
      </Button>
    </form>
  );
}
