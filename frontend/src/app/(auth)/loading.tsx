import { LogoLoader } from "@/components/layout/logo-loader";

/** Shown while the next page loads: the animated logo, nothing else. */
export default function Loading() {
  return <LogoLoader className="min-h-[60vh]" />;
}
