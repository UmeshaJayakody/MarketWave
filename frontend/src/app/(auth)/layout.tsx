import { CheckCircle2Icon } from "lucide-react";
import { Logo } from "@/components/layout/logo";
import { ThemeToggle } from "@/components/layout/theme-toggle";

const POINTS = [
  "Chat with sellers in real time",
  "Get alerts when your wanted vehicle is listed",
  "Dealers: your own branded website",
];

/** Split screen on desktop (brand panel + form), single column on phones. */
export default function AuthLayout({ children }: LayoutProps<"/">) {
  return (
    <div className="grid min-h-dvh lg:grid-cols-2">
      <aside className="relative hidden flex-col justify-between overflow-hidden bg-primary p-10 text-primary-foreground lg:flex">
        <div aria-hidden className="absolute -right-24 -bottom-24 size-96 rounded-full bg-accent/30 blur-3xl" />
        <Logo className="[&_span]:text-primary-foreground [&_.text-primary]:text-accent" />
        <div className="relative flex flex-col gap-6">
          <h2 className="max-w-md text-4xl font-bold leading-tight text-balance">
            Buy and sell vehicles with people you can trust.
          </h2>
          <ul className="flex flex-col gap-3 text-primary-foreground/90">
            {POINTS.map((point) => (
              <li key={point} className="flex items-center gap-3">
                <CheckCircle2Icon className="size-5 text-accent" />
                {point}
              </li>
            ))}
          </ul>
        </div>
        <p className="relative text-sm text-primary-foreground/70">&copy; MarketWave</p>
      </aside>

      <main className="flex flex-col">
        <div className="flex items-center justify-between p-4 lg:justify-end">
          <Logo className="lg:hidden" />
          <ThemeToggle />
        </div>
        <div className="flex flex-1 items-center justify-center px-4 pb-12">
          <div className="w-full max-w-md">{children}</div>
        </div>
      </main>
    </div>
  );
}
