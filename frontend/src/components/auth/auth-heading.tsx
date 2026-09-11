import type { ReactNode } from "react";

/** The top of an auth form: the page's one heading and a line under it (often a link). */
export function AuthHeading({ title, children }: { title: ReactNode; children?: ReactNode }) {
  return (
    <div className="flex flex-col gap-2">
      <h1 className="text-[clamp(2rem,1.7rem+1.2vw,2.5rem)] leading-none font-bold tracking-[-0.04em]">{title}</h1>
      {children && <p className="text-sm text-muted-foreground">{children}</p>}
    </div>
  );
}

/** "or with email" between the Google button and the form. */
export function AuthDivider({ children = "or with email" }: { children?: ReactNode }) {
  return (
    <div className="flex items-center gap-3 text-xs text-muted-foreground">
      <span className="h-px flex-1 bg-border" />
      {children}
      <span className="h-px flex-1 bg-border" />
    </div>
  );
}
