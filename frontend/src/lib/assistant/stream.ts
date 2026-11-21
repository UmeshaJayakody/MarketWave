import { apiBase, refreshSession } from "@/lib/api/client";
import { ApiError, type Problem } from "@/lib/api/problem";
import { useAuthStore } from "@/lib/auth/store";
import type { AssistantEvent } from "./types";

const VISITOR_KEY = "marketwave-assistant-visitor";

/**
 * The id this browser keeps for its anonymous chats (assistant-service stores only a hash of
 * it). Made once; without storage it lives as long as the page.
 */
let memoryVisitor: string | null = null;
export function visitorId(): string {
  try {
    const stored = localStorage.getItem(VISITOR_KEY);
    if (stored) return stored;
    const made = crypto.randomUUID();
    localStorage.setItem(VISITOR_KEY, made);
    return made;
  } catch {
    memoryVisitor ??= crypto.randomUUID();
    return memoryVisitor;
  }
}

/**
 * Splits server-sent events out of a growing buffer: complete events are returned, and what's
 * left (an event still arriving) is kept for the next chunk.
 */
export function readEvents(buffer: string): { events: AssistantEvent[]; rest: string } {
  const blocks = buffer.replace(/\r\n/g, "\n").split("\n\n");
  const rest = blocks.pop() ?? "";
  const events: AssistantEvent[] = [];
  for (const block of blocks) {
    let name: string | null = null;
    const data: string[] = [];
    for (const line of block.split("\n")) {
      if (line.startsWith("event:")) name = line.slice(6).trim();
      else if (line.startsWith("data:")) data.push(line.slice(5).replace(/^ /, ""));
    }
    if (!name || data.length === 0) continue;
    try {
      events.push({ event: name, data: JSON.parse(data.join("\n")) } as AssistantEvent);
    } catch {
      // A malformed event is skipped; the answer carries on.
    }
  }
  return { events, rest };
}

/**
 * Asks the assistant and hands each event to `onEvent` as it arrives. A refusal (too many
 * questions today, a bad question, someone else's chat) throws an ApiError before anything
 * streams. A signed-in visitor's token is sent, refreshed once if it has run out.
 */
export async function askAssistant({ question, conversationId, signal, onEvent }: {
  question: string;
  conversationId: string | null;
  signal?: AbortSignal;
  onEvent: (event: AssistantEvent) => void;
}): Promise<void> {
  const send = (token: string | null) => fetch(`${apiBase()}/api/v1/assistant/messages`, {
    method: "POST",
    headers: {
      Accept: "text/event-stream, application/problem+json",
      "Content-Type": "application/json",
      "X-Assistant-Visitor": visitorId(),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: JSON.stringify({ question, conversationId }),
    credentials: "include",
    signal,
  });

  let response = await send(useAuthStore.getState().accessToken);
  if (response.status === 401 && useAuthStore.getState().accessToken && (await refreshSession())) {
    response = await send(useAuthStore.getState().accessToken);
  }
  if (!response.ok || !response.body) {
    let problem: Problem = { status: response.status, title: response.statusText };
    try {
      problem = { ...(await response.json()), status: response.status };
    } catch {
      // No problem body: the status says enough.
    }
    throw new ApiError(problem);
  }

  const reader = response.body.getReader();
  const decoder = new TextDecoder();
  let buffer = "";
  for (;;) {
    const { done, value } = await reader.read();
    if (done) break;
    buffer += decoder.decode(value, { stream: true });
    const { events, rest } = readEvents(buffer);
    buffer = rest;
    events.forEach(onEvent);
  }
  readEvents(buffer + "\n\n").events.forEach(onEvent);
}
