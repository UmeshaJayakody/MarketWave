import type { Metadata } from "next";
import { RequireAuth } from "@/components/auth/require-auth";

export const metadata: Metadata = { title: "Website editor", robots: { index: false } };

/** Full-screen tools without the marketplace header and footer. */
export default function EditorLayout({ children }: LayoutProps<"/">) {
  return (
    <div className="flex min-h-dvh flex-col">
      <RequireAuth>{children}</RequireAuth>
    </div>
  );
}
