import type { TemplateView } from "@/lib/sites/types";
import { cn } from "@/lib/utils";

/**
 * A starter design drawn small from its own theme: light or dark, a header, a banner in its
 * main colour with a button in its accent, and a row of stock. Decorative; the name and
 * description next to it say what it is.
 */
export function TemplateSwatch({ template }: { template: TemplateView }) {
  return (
    <span className={cn("flex h-28 flex-col overflow-hidden border bg-background", template.mode === "dark" ? "night" : "day")}>
      <span className="flex h-5 shrink-0 items-center gap-1.5 border-b px-2">
        <span className="size-2" style={{ background: template.primary }} />
        <span className="h-1 w-8 bg-foreground/70" />
        <span className="ml-auto flex gap-1">
          {[0, 1, 2].map((item) => <span key={item} className="h-1 w-3 bg-muted-foreground/50" />)}
        </span>
      </span>
      <span className="flex flex-1 flex-col justify-center gap-1 px-2.5" style={{ background: template.primary }}>
        <span className="h-1.5 w-3/5 bg-white/85" />
        <span className="h-1.5 w-2/5 bg-white/60" />
        <span className="mt-1 h-2.5 w-10" style={{ background: template.accent }} />
      </span>
      <span className="grid shrink-0 grid-cols-3 gap-1 p-1.5">
        {[0, 1, 2].map((item) => <span key={item} className="h-5 bg-muted" />)}
      </span>
    </span>
  );
}
