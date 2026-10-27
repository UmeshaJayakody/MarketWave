import { api } from "@/lib/api/client";
import { isApiError } from "@/lib/api/problem";
import { useAuthStore } from "./store";
import type { AuthResponse, Session, User, UserSettings } from "./types";

/** Auth endpoints never send the (possibly expired) access token: a stale one would be rejected first. */
const anonymous = { auth: false } as const;

function remember(response: AuthResponse): AuthResponse {
  useAuthStore.getState().setSession(response);
  return response;
}

export interface RegisterInput {
  email: string;
  password: string;
  firstName: string;
  lastName?: string;
  phone?: string;
  country: string;
  city?: string;
  seller: boolean;
}

export const authApi = {
  register: async (input: RegisterInput) =>
    remember(await api<AuthResponse>("/api/v1/auth/register", { method: "POST", body: input, ...anonymous })),

  login: async (email: string, password: string) =>
    remember(await api<AuthResponse>("/api/v1/auth/login", { method: "POST", body: { email, password }, ...anonymous })),

  google: async (credential: string, country?: string) =>
    remember(await api<AuthResponse>("/api/v1/auth/google", { method: "POST", body: { credential, country }, ...anonymous })),

  /**
   * Ends the session on the server, then here. If the server can't be reached the session stays
   * (and the error is thrown): its cookie would sign the browser back in on the next visit.
   */
  logout: async () => {
    try {
      await api<void>("/api/v1/auth/logout", { method: "POST", ...anonymous });
    } catch (error) {
      // Already ended (expired or revoked elsewhere): nothing left to end on the server.
      if (!(isApiError(error) && error.status === 401)) throw error;
    }
    useAuthStore.getState().clear();
  },

  verifyEmail: (token: string) => api<void>("/api/v1/auth/verify-email", { method: "POST", body: { token }, ...anonymous }),

  resendVerification: () => api<void>("/api/v1/auth/verify-email/resend", { method: "POST" }),

  forgotPassword: (email: string) =>
    api<void>("/api/v1/auth/forgot-password", { method: "POST", body: { email }, ...anonymous }),

  resetPassword: (token: string, newPassword: string) =>
    api<void>("/api/v1/auth/reset-password", { method: "POST", body: { token, newPassword }, ...anonymous }),

  changePassword: (currentPassword: string, newPassword: string) =>
    api<void>("/api/v1/auth/password", { method: "POST", body: { currentPassword, newPassword } }),

  sessions: () => api<Session[]>("/api/v1/auth/sessions"),

  endSession: (sessionId: string) => api<void>(`/api/v1/auth/sessions/${sessionId}`, { method: "DELETE" }),
};

export interface ProfileInput {
  firstName: string;
  lastName?: string;
  phone?: string;
  country: string;
  city?: string;
  avatarUrl?: string;
}

export const accountApi = {
  me: () => api<User>("/api/v1/me"),
  updateProfile: (input: ProfileInput) => api<User>("/api/v1/me", { method: "PATCH", body: input }),
  updateSettings: (settings: UserSettings) => api<User>("/api/v1/me/settings", { method: "PUT", body: settings }),
  becomeSeller: () => api<User>("/api/v1/me/seller", { method: "POST" }),
};
