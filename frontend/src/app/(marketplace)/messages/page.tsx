import { MessageSquareIcon } from "lucide-react";

// Rendered in the browser after the session check (see layout).
export const instant = false;

/** Desktop: the right-hand pane until a conversation is picked (phones show the list instead). */
export default function MessagesPage() {
  return (
    <div className="flex flex-1 flex-col items-center justify-center gap-2 p-6 text-center text-sm text-muted-foreground">
      <MessageSquareIcon className="size-10" />
      <p>Pick a conversation to read it.</p>
    </div>
  );
}
