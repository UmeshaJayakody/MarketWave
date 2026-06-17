import { ReportsList } from "@/components/admin/reports-list";

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function ReportsPage() {
  return (
    <div className="flex flex-col gap-4">
      <h2 className="text-xl font-semibold">Open reports</h2>
      <ReportsList />
    </div>
  );
}
