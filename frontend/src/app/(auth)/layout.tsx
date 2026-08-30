import Image from "next/image";
import { Logo } from "@/components/layout/logo";
import { ThemeToggle } from "@/components/layout/theme-toggle";

const POINTS = [
  "Chat with sellers in real time",
  "See how a model's price has moved before you deal",
  "Get alerts when your wanted vehicle is listed",
  "Dealers: your own branded website",
];

/** Split screen on desktop (a dark photo panel + the form), single column on phones. */
export default function AuthLayout({ children }: LayoutProps<"/">) {
  return (
    <div className="grid min-h-dvh lg:grid-cols-2">
      <aside className="night relative isolate hidden flex-col justify-between overflow-hidden p-10 lg:flex">
        <Image src="/images/auth/sign-in.jpg" alt="" fill priority sizes="50vw" className="-z-20 object-cover" />
        <div aria-hidden className="absolute inset-0 -z-10 bg-[linear-gradient(0deg,rgb(10_10_11/0.94)_15%,rgb(10_10_11/0.4)_60%,rgb(10_10_11/0.75)_100%)]" />
        <Logo />
        <div className="flex flex-col gap-6">
          <p className="eyebrow">Sri Lanka&apos;s vehicle marketplace</p>
          <h2 className="title max-w-md">Buy and sell vehicles with people you can trust.</h2>
          <ul className="flex flex-col gap-3 text-[#c9c7c0]">
            {POINTS.map((point) => (
              <li key={point} className="flex items-baseline gap-3">
                <span aria-hidden className="size-2.5 shrink-0 translate-y-px bg-brand" />
                {point}
              </li>
            ))}
          </ul>
        </div>
        <p className="text-sm text-muted-foreground">&copy; MarketWave</p>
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
