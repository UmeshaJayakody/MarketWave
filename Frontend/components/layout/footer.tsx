import Link from 'next/link';
import { Car, Mail, Phone, MapPin, ExternalLink } from 'lucide-react';

const footerLinks = {
  marketplace: [
    { label: 'Browse Vehicles', href: '/vehicles' },
    { label: 'Dealerships', href: '/stores' },
    { label: 'Post an Ad', href: '/seller/ads/create' },
    { label: 'Price Estimator', href: '/my/garage' },
    { label: 'Order Requests', href: '/my/order-requests' },
  ],
  company: [
    { label: 'About Us', href: '/about' },
    { label: 'Blog', href: '/blog' },
    { label: 'Contact', href: '/contact' },
    { label: 'Careers', href: '/about#careers' },
  ],
  support: [
    { label: 'Help Center', href: '/contact' },
    { label: 'Terms of Service', href: '/terms' },
    { label: 'Privacy Policy', href: '/privacy' },
    { label: 'Cookie Policy', href: '/privacy#cookies' },
    { label: 'Advertise', href: '/seller/payments' },
  ],
};

export function Footer() {
  const year = new Date().getFullYear();

  return (
    <footer className="border-t border-black/[0.06] bg-white/70 backdrop-blur-sm mt-auto">
      <div className="container py-14">
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-10">
          {/* Brand */}
          <div className="lg:col-span-2">
            <Link href="/" className="flex items-center gap-2.5 mb-4">
              <div className="w-8 h-8 bg-[#1a56db] rounded-[8px] flex items-center justify-center">
                <Car className="w-4.5 h-4.5 text-white" style={{ width: 18, height: 18 }} />
              </div>
              <span className="text-base font-bold text-[#0f172a]">MarketWave</span>
            </Link>
            <p className="text-sm text-[#6b7280] leading-relaxed max-w-xs">
              The trusted multi-country vehicle marketplace connecting buyers with trusted sellers and dealers.
            </p>
            <div className="mt-5 space-y-2.5">
              <a
                href="mailto:support@marketwave.com"
                className="flex items-center gap-2 text-sm text-[#6b7280] hover:text-[#1a56db] transition-colors"
              >
                <Mail className="w-4 h-4" />
                support@marketwave.com
              </a>
              <a
                href="tel:+94112345678"
                className="flex items-center gap-2 text-sm text-[#6b7280] hover:text-[#1a56db] transition-colors"
              >
                <Phone className="w-4 h-4" />
                +94 11 234 5678
              </a>
              <span className="flex items-center gap-2 text-sm text-[#6b7280]">
                <MapPin className="w-4 h-4 shrink-0" />
                Colombo, Sri Lanka
              </span>
            </div>
          </div>

          {/* Marketplace */}
          <div>
            <h3 className="text-xs font-semibold text-[#0f172a] uppercase tracking-wider mb-4">Marketplace</h3>
            <ul className="space-y-2.5">
              {footerLinks.marketplace.map((link) => (
                <li key={link.href}>
                  <Link
                    href={link.href}
                    className="text-sm text-[#6b7280] hover:text-[#1a56db] transition-colors"
                  >
                    {link.label}
                  </Link>
                </li>
              ))}
            </ul>
          </div>

          {/* Company */}
          <div>
            <h3 className="text-xs font-semibold text-[#0f172a] uppercase tracking-wider mb-4">Company</h3>
            <ul className="space-y-2.5">
              {footerLinks.company.map((link) => (
                <li key={link.href}>
                  <Link
                    href={link.href}
                    className="text-sm text-[#6b7280] hover:text-[#1a56db] transition-colors"
                  >
                    {link.label}
                  </Link>
                </li>
              ))}
            </ul>
          </div>

          {/* Support */}
          <div>
            <h3 className="text-xs font-semibold text-[#0f172a] uppercase tracking-wider mb-4">Support</h3>
            <ul className="space-y-2.5">
              {footerLinks.support.map((link) => (
                <li key={link.href}>
                  <Link
                    href={link.href}
                    className="text-sm text-[#6b7280] hover:text-[#1a56db] transition-colors"
                  >
                    {link.label}
                  </Link>
                </li>
              ))}
            </ul>
          </div>
        </div>

        <div className="border-t border-black/[0.06] mt-10 pt-6 flex flex-col sm:flex-row items-center justify-between gap-3">
          <p className="text-xs text-[#9ca3af]">
            &copy; {year} MarketWave. All rights reserved.
          </p>
          <div className="flex items-center gap-4">
            <span className="text-xs text-[#9ca3af]">Available in: LK, MV, SG, AU</span>
            <a
              href="https://github.com"
              target="_blank"
              rel="noopener noreferrer"
              className="text-xs text-[#9ca3af] hover:text-[#374151] flex items-center gap-1 transition-colors"
            >
              GitHub <ExternalLink className="w-3 h-3" />
            </a>
          </div>
        </div>
      </div>
    </footer>
  );
}
