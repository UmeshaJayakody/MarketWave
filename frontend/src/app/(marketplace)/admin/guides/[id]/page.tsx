import { GuideEditorFromRoute } from "@/components/admin/guide-editor";

// Rendered in the browser after the session check (see layout); the id is read there too.
export const instant = false;

export default function EditGuidePage() {
  return <GuideEditorFromRoute />;
}
