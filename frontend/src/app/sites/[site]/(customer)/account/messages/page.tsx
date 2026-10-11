import { MessageSquareIcon } from "lucide-react";

// Rendered in the browser after the session check (see the account layout).
export const instant = false;

/** Desktop: the right-hand pane until a conversation is picked (phones show the list instead). */
export default function SiteMessagesPage() {
  return (
    <div className="flex flex-1 flex-col items-center justify-center gap-3 p-6 text-center text-sm text-muted-foreground">
      <span aria-hidden className="grid size-12 place-items-center rounded-pill bg-muted"><MessageSquareIcon className="size-5" /></span>
      <p>Pick a conversation to read it.</p>
    </div>
  );
}
