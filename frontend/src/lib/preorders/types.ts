/** Mirrors commerce-service's PreorderService views. */

/** ACTIVE people move through the stages; the last stage completes it. Cancelled and removed ones free their place. */
export type PreorderStatus = "ACTIVE" | "COMPLETED" | "CANCELLED" | "REMOVED";

/** Which side of the registration the viewer is on. */
export type PreorderRole = "BUYER" | "SELLER";

export interface Stage {
  key: string;
  label: string;
}

/** What anyone sees about a pre-order ad. */
export interface PreorderAd {
  adId: string;
  preOrder: boolean;
  /** Live, open and with a place left. */
  takesRegistrations: boolean;
  open: boolean;
  places: number;
  registered: number;
  note: string | null;
  stages: Stage[];
}

export interface StageCount extends Stage {
  people: number;
}

/** One of the dealer's pre-order ads. */
export interface DealerPreorderAd {
  adId: string;
  title: string;
  slug: string;
  imageUrl: string | null;
  live: boolean;
  expectedArrival: string | null;
  open: boolean;
  places: number;
  registered: number;
  completed: number;
  deposits: number;
  note: string | null;
  stages: StageCount[];
}

export interface Deposit {
  amount: number;
  currency: string | null;
  reference: string | null;
  paidOn: string;
}

export interface Registration {
  id: string;
  adId: string;
  title: string;
  slug: string;
  imageUrl: string | null;
  role: PreorderRole;
  buyerName: string;
  email: string | null;
  phone: string;
  message: string | null;
  status: PreorderStatus;
  stageKey: string;
  stageLabel: string;
  /** 0-based position of the current stage among stageCount. */
  stageIndex: number;
  stageCount: number;
  deposit: Deposit | null;
  closedReason: string | null;
  createdAt: string;
  updatedAt: string;
  /** Registered on the dealer's own website, by one of its customers. */
  fromWebsite: boolean;
}

export interface Step extends Stage {
  state: "DONE" | "CURRENT" | "NEXT";
  at: string | null;
  note: string | null;
}

export interface HistoryLine {
  kind: "REGISTERED" | "STAGE" | "DEPOSIT" | "CANCELLED" | "REMOVED";
  stage: string | null;
  note: string | null;
  /** "You", "Dealer", or the buyer's name. */
  by: string;
  at: string;
}

export interface PreorderMessage {
  id: string;
  mine: boolean;
  from: string;
  body: string;
  /** Sent to everyone registered at once. */
  broadcast: boolean;
  sentAt: string;
}

export interface PreorderDetail {
  registration: Registration;
  steps: Step[];
  history: HistoryLine[];
  messages: PreorderMessage[];
}

export interface PreorderStats {
  vehicles: number;
  places: number;
  registered: number;
  active: number;
  completed: number;
  deposits: number;
}

export interface PreorderSettingsInput {
  places: number;
  open: boolean;
  note?: string;
  /** Keep an existing stage by its key; a new stage has none. */
  stages?: { key?: string; label: string }[];
}
