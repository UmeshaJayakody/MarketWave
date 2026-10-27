"use client";

import { Logo } from "@/components/layout/logo";
import { ErrorPanel } from "@/components/layout/error-panel";

/** Pages outside the marketplace chrome (sign-in, the website editor) that failed to load. */
export default function AppError(props: { error: Error & { digest?: string }; retry: () => void }) {
  return (
    <div className="flex min-h-dvh flex-col">
      <div className="mx-auto w-full max-w-7xl px-4 py-5 sm:px-6 lg:px-8">
        <Logo />
      </div>
      <main id="main" className="flex flex-1 flex-col">
        <ErrorPanel {...props} />
      </main>
    </div>
  );
}
