import { STRENGTH_LABELS, passwordStrength } from "@/lib/auth/password";
import { cn } from "@/lib/utils";

const COLORS = ["bg-destructive", "bg-destructive", "bg-warning", "bg-success", "bg-success"];

export function PasswordStrength({ password }: { password: string }) {
  const strength = passwordStrength(password);
  if (!password) return null;
  return (
    <div className="flex items-center gap-2" aria-live="polite">
      <div className="flex flex-1 gap-1">
        {[1, 2, 3, 4].map((level) => (
          <span
            key={level}
            className={cn("h-1.5 flex-1 rounded-pill transition-colors", level <= strength ? COLORS[strength] : "bg-muted")}
          />
        ))}
      </div>
      <span className="w-16 text-right text-xs text-muted-foreground">{STRENGTH_LABELS[strength]}</span>
    </div>
  );
}
