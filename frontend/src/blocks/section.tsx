import type { ReactNode } from "react";
import { cn } from "@/lib/utils";

/** Small caps above a heading, in the dealer's colour (a shade that reads on the background). */
export function Eyebrow({ children, className }: { children: ReactNode; className?: string }) {
  return <p className={cn("eyebrow", className)}>{children}</p>;
}

/**
 * Consistent spacing and width for every block, on a plain, subtle or night band. The
 * eyebrow, heading and subheading are optional.
 */
export function Section({
  eyebrow,
  heading,
  subheading,
  children,
  className,
  align = "left",
  narrow,
  tone = "plain",
}: {
  eyebrow?: string;
  heading?: string;
  subheading?: string;
  children: ReactNode;
  className?: string;
  align?: "left" | "center";
  narrow?: boolean;
  tone?: "plain" | "subtle" | "night";
}) {
  return (
    <section
      className={cn(
        "px-4 py-12 @3xl:px-8 @3xl:py-20",
        tone === "subtle" && "bg-subtle",
        tone === "night" && "night hairline-brand",
        className,
      )}
    >
      <div className={cn("mx-auto flex flex-col gap-8", narrow ? "max-w-3xl" : "max-w-6xl")}>
        {(eyebrow || heading || subheading) && (
          <div className={cn("flex flex-col gap-3", align === "center" && "items-center text-center")}>
            {eyebrow && <Eyebrow>{eyebrow}</Eyebrow>}
            {heading && <h2 className="text-3xl leading-[1.05] font-bold tracking-[-0.035em] text-balance @3xl:text-[2.75rem]">{heading}</h2>}
            {subheading && <p className="max-w-2xl text-muted-foreground text-pretty @3xl:text-lg">{subheading}</p>}
          </div>
        )}
        {children}
      </div>
    </section>
  );
}
