import { create } from "zustand";
import type { AuthResponse, User } from "./types";

type Status = "loading" | "authenticated" | "anonymous";

interface AuthState {
  status: Status;
  accessToken: string | null;
  expiresAt: number | null;
  user: User | null;
  setSession: (response: AuthResponse) => void;
  setUser: (user: User) => void;
  clear: () => void;
}

/**
 * Session state. The access token lives only in memory (never localStorage), so a script
 * injected into the page cannot read it from storage; a reload restores the session from
 * the httpOnly refresh cookie instead.
 */
export const useAuthStore = create<AuthState>((set) => ({
  status: "loading",
  accessToken: null,
  expiresAt: null,
  user: null,
  setSession: (response) =>
    set({
      status: "authenticated",
      accessToken: response.accessToken,
      expiresAt: Date.parse(response.expiresAt),
      user: response.user,
    }),
  setUser: (user) => set({ user }),
  clear: () => set({ status: "anonymous", accessToken: null, expiresAt: null, user: null }),
}));

export const hasRole = (user: User | null, role: User["roles"][number]) => user?.roles.includes(role) ?? false;
