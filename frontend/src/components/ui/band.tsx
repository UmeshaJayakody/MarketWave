import type { ComponentProps } from "react";
import { cn } from "@/lib/utils";
import { Container } from "./container";

const TONES = {
  plain: "",
  subtle: "border-y bg-subtle",
  // Dark, for photography and closing calls to action, with a brand hairline on top.
  night: "night hairline-brand",
};

/** A full-width section of a page, with the page column inside. */
export function Band({
  tone = "plain",
  glow,
  className,
  inner,
  children,
  ...props
}: ComponentProps<"section"> & {
  tone?: keyof typeof TONES;
  /** One soft orange glow (night bands only). */
  glow?: boolean;
  /** Classes for the inner column. */
  inner?: string;
}) {
  return (
    <section className={cn("relative isolate py-16 sm:py-24", TONES[tone], glow && tone === "night" && "glow-brand", className)} {...props}>
      <Container className={inner}>{children}</Container>
    </section>
  );
}
