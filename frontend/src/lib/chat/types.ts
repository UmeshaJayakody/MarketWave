export interface ChatAd {
  id: string;
  slug: string;
  title: string;
  imageUrl: string | null;
  price: number | null;
  currency: string | null;
  /** What the conversation is about: an ad, a vehicle for rent (the price is per day) or a trip bus (per km). */
  subject: "AD" | "RENTAL" | "TRIP";
}

/** The person, or the dealer's store, on the other side. */
export interface Party {
  id: string;
  name: string;
  store: boolean;
  /** A buyer who wrote from the dealer's own website (shown to the dealer). */
  website: boolean;
}

export type ChatRole = "BUYER" | "SELLER";

export interface ConversationSummary {
  id: string;
  role: ChatRole;
  ad: ChatAd;
  other: Party;
  lastMessagePreview: string | null;
  lastMessageAt: string;
  lastMessageMine: boolean;
  unread: number;
}

export interface Conversation {
  id: string;
  role: ChatRole;
  ad: ChatAd;
  other: Party;
  lastSeq: number;
  myReadSeq: number;
  /** The viewer's messages up to this number have been seen. */
  otherReadSeq: number;
  unread: number;
  otherConnected: boolean;
  createdAt: string;
}

export interface Message {
  id: string;
  conversationId: string;
  seq: number;
  senderId: string;
  clientMessageId: string;
  body: string;
  sentAt: string;
}

/** A message on its way: shown straight away, replaced by the stored one when it arrives. */
export interface PendingMessage {
  clientMessageId: string;
  body: string;
  status: "sending" | "failed";
}
