import { ModerationQueue } from "@/components/admin/moderation-queue";

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function ModerationPage() {
  return (
    <div className="flex flex-col gap-4">
      <h2 className="text-[1.75rem] leading-tight font-bold tracking-[-0.035em]">Review queue</h2>
      <ModerationQueue />
    </div>
  );
}
