import type { ReactNode } from "react";
import { cn } from "@/lib/utils";

/** Consistent spacing and width for every block; the heading is optional. */
export function Section({
  heading,
  subheading,
  children,
  className,
  align = "left",
  narrow,
}: {
  heading?: string;
  subheading?: string;
  children: ReactNode;
  className?: string;
  align?: "left" | "center";
  narrow?: boolean;
}) {
  return (
    <section className={cn("px-4 py-12 @3xl:px-8 @3xl:py-16", className)}>
      <div className={cn("mx-auto flex flex-col gap-6", narrow ? "max-w-3xl" : "max-w-6xl")}>
        {(heading || subheading) && (
          <div className={cn("flex flex-col gap-2", align === "center" && "items-center text-center")}>
            {heading && <h2 className="text-2xl font-bold tracking-tight @3xl:text-3xl">{heading}</h2>}
            {subheading && <p className="max-w-2xl text-muted-foreground">{subheading}</p>}
          </div>
        )}
        {children}
      </div>
    </section>
  );
}
