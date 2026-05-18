import type { Metadata } from 'next';
import { Inter } from 'next/font/google';
import './globals.css';
import { Navigation } from '@/components/layout/navigation';
import { Footer } from '@/components/layout/footer';
import { QueryProvider } from '@/lib/providers/query-provider';
import { Toaster } from 'sonner';

const inter = Inter({
  subsets: ['latin'],
  variable: '--font-inter',
  display: 'swap',
});

export const metadata: Metadata = {
  title: { default: 'MarketWave', template: '%s | MarketWave' },
  description: 'The trusted multi-country vehicle marketplace. Buy, sell and discover vehicles from verified dealers and private sellers.',
  keywords: ['vehicles', 'cars', 'marketplace', 'buy car', 'sell car', 'used cars'],
  openGraph: {
    type: 'website',
    siteName: 'MarketWave',
  },
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en" className={inter.variable}>
      <body>
        <QueryProvider>
          <div className="flex flex-col min-h-screen">
            <Navigation />
            <main className="flex-1 page-enter">{children}</main>
            <Footer />
          </div>
          <Toaster
            position="top-right"
            richColors
            toastOptions={{
              classNames: {
                toast: 'glass-card text-sm',
              },
            }}
          />
        </QueryProvider>
      </body>
    </html>
  );
}
