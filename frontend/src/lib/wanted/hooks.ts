"use client";

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { useAuthStore } from "@/lib/auth/store";
import { wantedApi } from "./api";

export const wantedKeys = {
  all: ["wanted"] as const,
  board: (category?: string) => ["wanted", "board", category ?? "ALL"] as const,
  mine: ["wanted", "mine"] as const,
  detail: (id: string) => ["wanted", "detail", id] as const,
  matches: (id: string) => ["wanted", "matches", id] as const,
};

/** The board, read with the viewer's session when there is one (to mark their own requests). */
export function useWantedBoard(category?: string) {
  const status = useAuthStore((state) => state.status);
  return useQuery({
    queryKey: wantedKeys.board(category),
    queryFn: () => wantedApi.board(category),
    enabled: status !== "loading",
    // Switching category keeps the last list up until the next one arrives.
    placeholderData: keepPreviousData,
  });
}

export function useWantedRequest(id: string) {
  const status = useAuthStore((state) => state.status);
  return useQuery({ queryKey: wantedKeys.detail(id), queryFn: () => wantedApi.get(id), enabled: status !== "loading" });
}

export function useMyWanted() {
  return useQuery({ queryKey: wantedKeys.mine, queryFn: wantedApi.mine });
}

export function useWantedMatches(id: string, enabled: boolean) {
  return useQuery({ queryKey: wantedKeys.matches(id), queryFn: () => wantedApi.matches(id), enabled });
}
