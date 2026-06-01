import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { useAuthStore } from "@/lib/auth/store";
import type { AuthResponse } from "@/lib/auth/types";
import { api, refreshSession } from "./client";
import { ApiError } from "./problem";

function json(status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
}

const session = (token: string): AuthResponse => ({
  accessToken: token,
  tokenType: "Bearer",
  expiresAt: new Date(Date.now() + 900_000).toISOString(),
  user: { id: "u1", email: "a@b.c", roles: ["BUYER"] } as AuthResponse["user"],
});

describe("api client", () => {
  const fetchMock = vi.fn<typeof fetch>();

  beforeEach(() => {
    vi.stubGlobal("fetch", fetchMock);
    useAuthStore.getState().setSession(session("expired-token"));
  });

  afterEach(() => {
    fetchMock.mockReset();
    vi.unstubAllGlobals();
  });

  it("sends the access token and returns parsed JSON", async () => {
    fetchMock.mockResolvedValueOnce(json(200, { ok: true }));

    await expect(api("/api/v1/me")).resolves.toEqual({ ok: true });
    const [, init] = fetchMock.mock.calls[0];
    expect((init?.headers as Record<string, string>).Authorization).toBe("Bearer expired-token");
  });

  it("refreshes once on 401 and retries with the new token", async () => {
    fetchMock
      .mockResolvedValueOnce(json(401, { code: "UNAUTHORIZED" }))
      .mockResolvedValueOnce(json(200, session("fresh-token")))
      .mockResolvedValueOnce(json(200, { id: "u1" }));

    await expect(api("/api/v1/me")).resolves.toEqual({ id: "u1" });
    expect(fetchMock.mock.calls[1][0]).toContain("/api/v1/auth/refresh");
    const retryHeaders = fetchMock.mock.calls[2][1]?.headers as Record<string, string>;
    expect(retryHeaders.Authorization).toBe("Bearer fresh-token");
  });

  it("shares one refresh between concurrent callers", async () => {
    let resolveRefresh!: (response: Response) => void;
    fetchMock.mockImplementationOnce(() => new Promise((resolve) => (resolveRefresh = resolve)));

    const first = refreshSession();
    const second = refreshSession();
    resolveRefresh(json(200, session("fresh-token")));

    await expect(Promise.all([first, second])).resolves.toEqual([true, true]);
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it("signs out locally when the refresh fails", async () => {
    fetchMock
      .mockResolvedValueOnce(json(401, { code: "UNAUTHORIZED" }))
      .mockResolvedValueOnce(json(401, { code: "REFRESH_TOKEN_REUSED" }));

    await expect(api("/api/v1/me")).rejects.toBeInstanceOf(ApiError);
    expect(useAuthStore.getState().status).toBe("anonymous");
  });

  it("does not attach a token or refresh for anonymous calls", async () => {
    fetchMock.mockResolvedValueOnce(json(401, { code: "INVALID_CREDENTIALS", detail: "Email or password is incorrect" }));

    const error = (await api("/api/v1/auth/login", { method: "POST", body: {}, auth: false }).catch((e: unknown) => e)) as ApiError;

    expect(error).toBeInstanceOf(ApiError);
    expect(error.code).toBe("INVALID_CREDENTIALS");
    expect(error.message).toBe("Email or password is incorrect");
    expect(fetchMock).toHaveBeenCalledTimes(1);
    expect((fetchMock.mock.calls[0][1]?.headers as Record<string, string>).Authorization).toBeUndefined();
  });
});
