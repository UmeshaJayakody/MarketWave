import { Suspense } from "react";
import { ConversationThread } from "@/components/chat/conversation-thread";
import { Skeleton } from "@/components/ui/skeleton";

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function ConversationPage() {
  return (
    <Suspense fallback={<Skeleton className="m-4 h-40" />}>
      <ConversationThread />
    </Suspense>
  );
}
