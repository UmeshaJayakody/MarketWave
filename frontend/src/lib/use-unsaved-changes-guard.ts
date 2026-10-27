"use client";

import { useCallback, useEffect } from "react";

const MESSAGE = "You have unsaved changes. Leave without saving them?";

/**
 * Asks before unsaved work is lost: closing or reloading the tab (the browser's own prompt),
 * and following a link to another page of the site. Returns a check for dialogs and sheets to
 * call before they close (true when it may close).
 */
export function useUnsavedChangesGuard(dirty: boolean, message = MESSAGE): () => boolean {
  useEffect(() => {
    if (!dirty) return;
    const beforeUnload = (event: BeforeUnloadEvent) => {
      event.preventDefault();
    };
    // In-app links change pages without unloading this one; ask on their clicks too. Runs in
    // the capture phase, before Next's Link, which leaves a prevented click alone.
    const onClick = (event: MouseEvent) => {
      if (event.defaultPrevented || event.button !== 0 || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return;
      const link = (event.target as Element | null)?.closest?.("a[href]") as HTMLAnchorElement | null;
      if (!link || link.target === "_blank" || link.hasAttribute("download")) return;
      const url = new URL(link.href, window.location.href);
      const samePage = url.pathname === window.location.pathname && url.search === window.location.search;
      if (url.origin !== window.location.origin || samePage) return;
      if (!window.confirm(message)) {
        event.preventDefault();
        event.stopPropagation();
      }
    };
    window.addEventListener("beforeunload", beforeUnload);
    document.addEventListener("click", onClick, true);
    return () => {
      window.removeEventListener("beforeunload", beforeUnload);
      document.removeEventListener("click", onClick, true);
    };
  }, [dirty, message]);

  return useCallback(() => !dirty || window.confirm(message), [dirty, message]);
}
