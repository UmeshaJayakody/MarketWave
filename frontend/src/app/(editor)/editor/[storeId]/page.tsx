import { Suspense } from "react";
import { SiteEditor } from "@/components/editor/site-editor";
import { LogoLoader } from "@/components/layout/logo-loader";

// Rendered in the browser after the session check: nothing server-rendered to validate.
export const instant = false;

export default function EditorPage() {
  return (
    <Suspense fallback={<LogoLoader className="m-4 h-[80vh]" />}>
      <SiteEditor />
    </Suspense>
  );
}
