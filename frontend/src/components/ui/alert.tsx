import { cva, type VariantProps } from "class-variance-authority";
import { AlertCircleIcon, CheckCircle2Icon, InfoIcon } from "lucide-react";
import type { ComponentProps } from "react";
import { cn } from "@/lib/utils";

const alertVariants = cva("flex gap-3 rounded-lg border p-3 text-sm [&>svg]:mt-0.5 [&>svg]:size-4 [&>svg]:shrink-0", {
  variants: {
    variant: {
      info: "border-primary/30 bg-primary/5 text-foreground [&>svg]:text-primary",
      success: "border-success/30 bg-success/10 text-foreground [&>svg]:text-success",
      error: "border-destructive/30 bg-destructive/10 text-foreground [&>svg]:text-destructive",
    },
  },
  defaultVariants: { variant: "info" },
});

const ICONS = { info: InfoIcon, success: CheckCircle2Icon, error: AlertCircleIcon };

export function Alert({
  className,
  variant,
  children,
  ...props
}: ComponentProps<"div"> & VariantProps<typeof alertVariants>) {
  const Icon = ICONS[variant ?? "info"];
  return (
    <div role={variant === "error" ? "alert" : "status"} className={cn(alertVariants({ variant }), className)} {...props}>
      <Icon aria-hidden />
      <div className="flex-1">{children}</div>
    </div>
  );
}
