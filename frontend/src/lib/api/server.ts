/**
 * Fetching from server components and route handlers. Uses the gateway's internal address
 * when running next to it (Docker network) and the public one otherwise. Anonymous only:
 * personalised data (likes, ownership) is fetched by client components.
 */
const INTERNAL_API = process.env.API_INTERNAL_URL ?? process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080";

export class ServerApiError extends Error {
  constructor(readonly status: number, path: string) {
    super(`API ${status} for ${path}`);
  }
}

/**
 * Returns null for 404 (so pages can call notFound()); throws for anything else so that
 * transient failures are not cached as "missing".
 */
export async function serverGet<T>(path: string): Promise<T | null> {
  const response = await fetch(`${INTERNAL_API}${path}`, { headers: { Accept: "application/json" } });
  if (response.status === 404 || response.status === 204) return null;
  if (!response.ok) throw new ServerApiError(response.status, path);
  return (await response.json()) as T;
}

/** Like serverGet, but a failure becomes the fallback (for optional page sections). */
export async function serverGetOr<T>(path: string, fallback: T): Promise<T> {
  try {
    return (await serverGet<T>(path)) ?? fallback;
  } catch {
    return fallback;
  }
}
