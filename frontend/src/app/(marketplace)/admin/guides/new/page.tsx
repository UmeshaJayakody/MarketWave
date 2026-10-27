import { GuideEditorPage } from "@/components/admin/guide-editor";

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function NewGuidePage() {
  return <GuideEditorPage id="new" />;
}
