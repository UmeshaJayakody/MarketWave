"use client";

import { MoonIcon, SunIcon } from "lucide-react";
import { useTheme } from "next-themes";
import { useSyncExternalStore } from "react";
import { Button } from "@/components/ui/button";

const noop = () => () => {};

export function ThemeToggle() {
  const { resolvedTheme, setTheme } = useTheme();
  // The server cannot know the visitor's theme: name the action only once in the browser.
  const hydrated = useSyncExternalStore(noop, () => true, () => false);
  const nextTheme = resolvedTheme === "dark" ? "light" : "dark";

  return (
    <Button variant="ghost" size="icon" onClick={() => setTheme(nextTheme)}
      aria-label={hydrated ? `Switch to ${nextTheme} mode` : "Switch light or dark mode"}>
      <SunIcon className="hidden dark:block" />
      <MoonIcon className="block dark:hidden" />
    </Button>
  );
}
