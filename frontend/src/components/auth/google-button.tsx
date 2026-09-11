"use client";

import { useTheme } from "next-themes";
import { useEffect, useRef } from "react";
import { AuthDivider } from "./auth-heading";

interface GoogleIdentity {
  accounts: {
    id: {
      initialize(options: { client_id: string; callback: (response: { credential: string }) => void }): void;
      renderButton(element: HTMLElement, options: Record<string, unknown>): void;
    };
  };
}

declare global {
  interface Window {
    google?: GoogleIdentity;
  }
}

const CLIENT_ID = process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID;
const SCRIPT_SRC = "https://accounts.google.com/gsi/client";

/**
 * "Continue with Google" via Google Identity Services. Google returns a signed ID token to
 * the page; identity-service verifies it server-side. Renders nothing when no client ID is
 * configured.
 */
export function GoogleButton({ onCredential }: { onCredential: (credential: string) => void }) {
  const container = useRef<HTMLDivElement>(null);
  const callback = useRef(onCredential);
  // Google draws its button once; draw it again when the theme changes so it matches.
  const { resolvedTheme } = useTheme();

  useEffect(() => {
    callback.current = onCredential;
  }, [onCredential]);

  useEffect(() => {
    if (!CLIENT_ID || !container.current) return;
    const element = container.current;

    const render = () => {
      window.google?.accounts.id.initialize({
        client_id: CLIENT_ID,
        callback: (response) => callback.current(response.credential),
      });
      element.replaceChildren();
      window.google?.accounts.id.renderButton(element, {
        theme: resolvedTheme === "dark" ? "filled_black" : "outline",
        size: "large",
        text: "continue_with",
        width: element.clientWidth || 320,
      });
    };

    if (window.google) {
      render();
      return;
    }
    let script = document.querySelector<HTMLScriptElement>(`script[src="${SCRIPT_SRC}"]`);
    if (!script) {
      script = document.createElement("script");
      script.src = SCRIPT_SRC;
      script.async = true;
      document.head.appendChild(script);
    }
    script.addEventListener("load", render);
    return () => script?.removeEventListener("load", render);
  }, [resolvedTheme]);

  if (!CLIENT_ID) return null;
  return (
    <>
      <div ref={container} className="flex min-h-11 w-full justify-center" />
      <AuthDivider />
    </>
  );
}
