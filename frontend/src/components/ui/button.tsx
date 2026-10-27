import { cva, type VariantProps } from "class-variance-authority";
import { Loader2Icon } from "lucide-react";
import { Slot } from "radix-ui";
import type { ComponentProps } from "react";
import { cn } from "@/lib/utils";

export const buttonVariants = cva(
  "inline-flex shrink-0 items-center justify-center gap-2 whitespace-nowrap rounded-md text-sm font-semibold transition-[color,background-color,border-color,transform] motion-safe:active:translate-y-px disabled:pointer-events-none disabled:not-aria-busy:opacity-50 [&_svg]:pointer-events-none [&_svg]:size-4 [&_svg]:shrink-0",
  {
    variants: {
      variant: {
        default: "bg-primary text-primary-foreground hover:bg-[color-mix(in_oklab,var(--primary)_85%,black)]",
        accent: "bg-accent text-accent-foreground hover:bg-[color-mix(in_oklab,var(--accent)_85%,black)]",
        // Ink on the page colour: the strong neutral button.
        secondary: "bg-foreground text-background hover:bg-foreground/85",
        outline: "border border-foreground/30 bg-transparent hover:border-foreground",
        ghost: "hover:bg-foreground/[0.07]",
        destructive: "bg-destructive text-destructive-foreground hover:bg-destructive/90",
        link: "text-primary underline-offset-4 hover:underline",
        // Over a photo: frosted, white text, readable on any image.
        onImage: "border border-white/25 bg-black/35 text-white backdrop-blur-sm hover:bg-black/55",
      },
      size: {
        sm: "h-9 px-3.5 text-[0.8125rem]",
        default: "h-11 px-5",
        lg: "h-12 px-6 text-base",
        icon: "size-10",
      },
    },
    defaultVariants: { variant: "default", size: "default" },
  },
);

type ButtonProps = ComponentProps<"button"> &
  VariantProps<typeof buttonVariants> & {
    /** Render the child element (e.g. a Link) with button styling instead of a <button>. */
    asChild?: boolean;
    /** Working: a spinner over the label (the width stays put), disabled, and aria-busy. */
    pending?: boolean;
  };

/** A button. It never submits a form unless given type="submit". */
export function Button({ className, variant, size, asChild = false, pending = false, type, disabled, children, ...props }: ButtonProps) {
  if (asChild) {
    return <Slot.Root data-slot="button" className={cn(buttonVariants({ variant, size, className }))} {...props}>{children}</Slot.Root>;
  }
  return (
    <button data-slot="button" type={type ?? "button"} disabled={disabled || pending} aria-busy={pending || undefined}
      className={cn(buttonVariants({ variant, size, className }), pending && "relative")} {...props}>
      {pending ? (
        <>
          {/* Transparent, not hidden: the label keeps the width and stays the button's name for screen readers. */}
          <span className="inline-flex items-center gap-2 opacity-0">{children}</span>
          <Loader2Icon aria-hidden className="absolute motion-safe:animate-spin" />
        </>
      ) : children}
    </button>
  );
}
