"use client";

import { useEffect } from "react";
import { errorMessage, isApiError } from "@/lib/api/problem";
import { siteApi } from "@/lib/sites/api";
import { useEditor } from "./editor-store";

const DEBOUNCE_MS = 1200;

/** Saves the draft now, if it has unsaved changes. Returns false if saving failed. */
export async function saveNow(): Promise<boolean> {
  const { storeId, document, version, revision, savedRevision, saveState, setSaving, saved, saveFailed } = useEditor.getState();
  if (!document || revision === savedRevision) return saveState !== "conflict";
  if (saveState === "conflict") return false;
  setSaving();
  try {
    const view = await siteApi.save(storeId, document, version);
    saved(view.version, revision);
    return true;
  } catch (error) {
    if (isApiError(error) && error.code === "STALE_VERSION") {
      saveFailed("conflict", error.message, revision);
    } else {
      const violations = isApiError(error) ? (error.problem.violations as string[] | undefined) : undefined;
      saveFailed("error", violations?.length ? `${errorMessage(error)} ${violations[0]}` : errorMessage(error), revision);
    }
    return false;
  }
}

/**
 * Autosave: a moment after the last change, PUT the draft with If-Match. Changes made while
 * a save is in flight are saved next. A conflict (someone else saved) stops autosaving until
 * the editor reloads, so nobody's work is silently overwritten.
 */
export function useAutosave() {
  const revision = useEditor((state) => state.revision);
  const savedRevision = useEditor((state) => state.savedRevision);
  const failedRevision = useEditor((state) => state.failedRevision);
  const saveState = useEditor((state) => state.saveState);

  useEffect(() => {
    if (revision === savedRevision || revision === failedRevision || saveState === "saving" || saveState === "conflict") return;
    const timer = setTimeout(() => void saveNow(), DEBOUNCE_MS);
    return () => clearTimeout(timer);
  }, [revision, savedRevision, failedRevision, saveState]);

  useEffect(() => {
    const warn = (event: BeforeUnloadEvent) => {
      const state = useEditor.getState();
      if (state.revision !== state.savedRevision) event.preventDefault();
    };
    window.addEventListener("beforeunload", warn);
    return () => window.removeEventListener("beforeunload", warn);
  }, []);
}
