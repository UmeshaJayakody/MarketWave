"use client";

import { useTheme } from "next-themes";
import { Toaster } from "sonner";

/**
 * Toasts in the site's own look, in the visitor's theme: a white (or near-black) card with a
 * coloured edge for success and errors, below the header so they never cover it.
 */
export function AppToaster() {
  const { resolvedTheme } = useTheme();
  return (
    <Toaster
      theme={resolvedTheme === "dark" ? "dark" : "light"}
      position="top-right"
      offset={{ top: "calc(var(--header-h) + 12px)", right: 16 }}
      mobileOffset={{ top: "calc(var(--header-h) + 8px)" }}
      closeButton
      // Sonner's own styles are specific; the trailing ! lets the site's tokens win.
      toastOptions={{
        classNames: {
          toast: "rounded-lg! border! border-border! bg-popover! text-popover-foreground! shadow-overlay! font-sans!",
          title: "font-semibold!",
          description: "text-muted-foreground!",
          success: "border-l-[3px]! border-l-success! [&_[data-icon]]:text-success!",
          error: "border-l-[3px]! border-l-destructive! [&_[data-icon]]:text-destructive!",
          info: "border-l-[3px]! border-l-primary! [&_[data-icon]]:text-primary!",
          actionButton: "rounded-md! bg-primary! text-primary-foreground! font-semibold!",
          cancelButton: "rounded-md! bg-muted! text-foreground!",
          closeButton: "border-border! bg-popover! text-muted-foreground! hover:text-foreground!",
        },
      }}
    />
  );
}
