import { useAuthStore } from "@/lib/auth/store";
import type { AuthResponse } from "@/lib/auth/types";
import { resolveTenant } from "@/lib/tenancy";
import { ApiError, type Problem } from "./problem";

export const API_URL = process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080";
const ROOT_DOMAIN = process.env.NEXT_PUBLIC_ROOT_DOMAIN ?? "localhost:3000";

/** In the browser, on a dealer's own address ({handle}.marketwave.lk) rather than MarketWave's. */
export function onDealerHost(): boolean {
  return typeof window !== "undefined" && resolveTenant(window.location.host, "/", ROOT_DOMAIN).kind === "site";
}

/**
 * Where the browser calls the API. On a dealer's own address it's that address's /api/v1,
 * which the app passes on to the gateway (proxy.ts): the sign-in cookie then belongs to the
 * dealer's site, which the browser wouldn't send from it to MarketWave's own API address.
 */
export function apiBase(): string {
  return onDealerHost() ? "" : API_URL;
}

type Method = "GET" | "POST" | "PUT" | "PATCH" | "DELETE";

export interface RequestOptions {
  method?: Method;
  body?: unknown;
  /** Attach the access token and retry once after a silent refresh on 401. Default true. */
  auth?: boolean;
  signal?: AbortSignal;
  headers?: Record<string, string>;
}

let refreshInFlight: Promise<boolean> | null = null;

/**
 * Exchanges the refresh cookie for a new access token. Concurrent callers share one
 * request (single flight): ten requests failing with 401 at once trigger one refresh, not
 * ten, which would otherwise race each other's token rotation.
 */
export function refreshSession(): Promise<boolean> {
  refreshInFlight ??= (async () => {
    try {
      const response = await fetch(`${apiBase()}/api/v1/auth/refresh`, { method: "POST", credentials: "include" });
      if (!response.ok) {
        useAuthStore.getState().clear();
        return false;
      }
      useAuthStore.getState().setSession((await response.json()) as AuthResponse);
      return true;
    } catch {
      useAuthStore.getState().clear();
      return false;
    } finally {
      refreshInFlight = null;
    }
  })();
  return refreshInFlight;
}

async function send(path: string, options: RequestOptions, accessToken: string | null): Promise<Response> {
  const headers: Record<string, string> = { Accept: "application/json", ...options.headers };
  if (options.body !== undefined) headers["Content-Type"] = "application/json";
  if (accessToken) headers.Authorization = `Bearer ${accessToken}`;

  return fetch(`${apiBase()}${path}`, {
    method: options.method ?? "GET",
    headers,
    body: options.body === undefined ? undefined : JSON.stringify(options.body),
    credentials: "include",
    signal: options.signal,
  });
}

async function toProblem(response: Response): Promise<Problem> {
  try {
    const body = (await response.json()) as Problem;
    return { ...body, status: response.status };
  } catch {
    return { status: response.status, title: response.statusText };
  }
}

/** Typed JSON call to the API gateway. Throws {@link ApiError} for any non-2xx response. */
export async function api<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const useAuth = options.auth ?? true;
  let response = await send(path, options, useAuth ? useAuthStore.getState().accessToken : null);

  if (response.status === 401 && useAuth && (await refreshSession())) {
    response = await send(path, options, useAuthStore.getState().accessToken);
  }

  if (!response.ok) throw new ApiError(await toProblem(response));
  if (response.status === 204 || response.status === 202) return undefined as T;
  const text = await response.text();
  return (text ? JSON.parse(text) : undefined) as T;
}
