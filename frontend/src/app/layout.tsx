import type { Metadata, Viewport } from "next";
import { Geist_Mono, Hanken_Grotesk } from "next/font/google";
import { Providers } from "./providers";
import "./globals.css";

// Dealer sites swap --font-brand for their own font (src/lib/sites/theme.ts).
const hanken = Hanken_Grotesk({ variable: "--font-brand", subsets: ["latin"] });
const geistMono = Geist_Mono({ variable: "--font-geist-mono", subsets: ["latin"] });

export const metadata: Metadata = {
  title: {
    default: "MarketWave: buy and sell vehicles",
    template: "%s | MarketWave",
  },
  description:
    "Find cars, SUVs, motorcycles and more from trusted sellers and dealers. Dealers get their own branded website.",
  applicationName: "MarketWave",
};

export const viewport: Viewport = {
  themeColor: [
    { media: "(prefers-color-scheme: light)", color: "#ffffff" },
    { media: "(prefers-color-scheme: dark)", color: "#111214" },
  ],
  // The on-screen keyboard shrinks the layout (messages keep the composer in view).
  interactiveWidget: "resizes-content",
};

/**
 * Root shell shared by the marketplace and every dealer site. Each of those adds its own
 * header/footer in its layout ((marketplace)/layout.tsx and sites/[site]/layout.tsx).
 */
export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="en" suppressHydrationWarning className={`${hanken.variable} ${geistMono.variable} h-full antialiased`}>
      <body className="flex min-h-full flex-col font-sans">
        <Providers>{children}</Providers>
      </body>
    </html>
  );
}
