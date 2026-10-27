/** CUSTOMER: an account on one dealer's website, never combined with the others. */
export type Role = "BUYER" | "SELLER" | "MODERATOR" | "ADMIN" | "CUSTOMER";

export interface UserSettings {
  language: "en" | "si" | "ta";
  currency: string;
  theme: "light" | "dark" | "system";
  emailNotifications: boolean;
  marketingEmails: boolean;
}

/** Mirrors identity-service's UserView. */
export interface User {
  id: string;
  email: string;
  firstName: string;
  lastName: string | null;
  displayName: string;
  phone: string | null;
  country: string;
  city: string | null;
  avatarUrl: string | null;
  roles: Role[];
  status: "ACTIVE" | "SUSPENDED";
  emailVerified: boolean;
  createdAt: string;
  lastLoginAt: string | null;
  settings: UserSettings;
  /** The store whose website this customer account belongs to; null for MarketWave accounts. */
  site: string | null;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: "Bearer";
  expiresAt: string;
  user: User;
}

export interface Session {
  id: string;
  userAgent: string | null;
  ipAddress: string | null;
  startedAt: string;
  lastActiveAt: string;
  expiresAt: string;
  current: boolean;
}

export const COUNTRIES = [
  { code: "LK", name: "Sri Lanka" },
  { code: "IN", name: "India" },
  { code: "AE", name: "United Arab Emirates" },
  { code: "AU", name: "Australia" },
  { code: "GB", name: "United Kingdom" },
  { code: "US", name: "United States" },
] as const;
