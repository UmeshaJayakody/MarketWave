/** What the assistant's tools found, drawn under its answer from the real data (assistant-service's Card). */
export type AssistantCard =
  | { kind: "vehicles"; title: string | null; items: CardVehicle[]; moreHref: string | null }
  | { kind: "comparison"; href: string; first: string; second: string; verdict: string | null }
  | { kind: "dealers"; items: CardDealer[] }
  | { kind: "stations"; items: CardStation[] }
  | { kind: "rentals"; items: CardRental[] }
  | { kind: "buses"; items: CardBus[] }
  | { kind: "reading"; items: CardLink[] }
  | { kind: "account"; title: string; items: CardLink[] };

export interface CardVehicle {
  slug: string;
  title: string;
  price: number | null;
  currency: string | null;
  year: number | null;
  mileageKm: number | null;
  city: string | null;
  imageUrl: string | null;
  dealer: boolean;
}

export interface CardDealer { handle: string; name: string; city: string | null; logoUrl: string | null; tagline: string | null }
export interface CardStation {
  slug: string; name: string; types: string[]; city: string | null; rating: number | null; openNow: boolean | null;
  distanceKm: number | null;
}
export interface CardRental {
  slug: string; title: string; dailyRate: number | null; driverOption: string | null; city: string | null;
  imageUrl: string | null; hostName: string | null;
}
export interface CardBus {
  slug: string; name: string; seats: number | null; perKmRate: number | null; city: string | null; imageUrl: string | null;
  operatorName: string | null;
}
export interface CardLink { title: string; detail: string | null; href: string }

export type ChatRole = "user" | "assistant";

/**
 * One message in the panel. An answer is "streaming" while it's written, then "done", or
 * "offline" (search and help without the model), or "failed" (cut short).
 */
export interface ChatMessage {
  id: string;
  role: ChatRole;
  text: string;
  cards: AssistantCard[];
  state: "streaming" | "done" | "offline" | "failed";
}

/** The events an answer streams, in order: conversation, then text and card, then done or error. */
export type AssistantEvent =
  | { event: "conversation"; data: { id: string; title: string } }
  | { event: "text"; data: { text: string } }
  | { event: "card"; data: AssistantCard }
  | { event: "done"; data: { messageId: string; offline: boolean; remainingToday: number } }
  | { event: "error"; data: { message: string } };

export interface AssistantStatus { available: boolean; signedIn: boolean; perDay: number; remainingToday: number }
export interface ConversationSummary { id: string; title: string; updatedAt: string }
export interface ConversationView {
  id: string;
  title: string;
  messages: { id: string; role: "USER" | "ASSISTANT"; text: string; cards: AssistantCard[]; createdAt: string }[];
}
