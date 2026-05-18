import type { Metadata } from 'next';
import { ShieldCheck, Globe, Zap, Users } from 'lucide-react';

export const metadata: Metadata = { title: 'About Us' };

const values = [
  { icon: ShieldCheck, title: 'Trust & Safety', description: 'Every seller is verified. Every listing is reviewed. We make sure you buy and sell with confidence.' },
  { icon: Globe, title: 'Multi-Country', description: 'Serving buyers and sellers across Sri Lanka, Maldives, Singapore, Australia, and growing.' },
  { icon: Zap, title: 'Instant Matching', description: 'Our smart matching engine connects buyers with the perfect vehicle, even before it hits the market.' },
  { icon: Users, title: 'Community First', description: 'Built around a community of automotive enthusiasts, dealers, and everyday buyers.' },
];

export default function AboutPage() {
  return (
    <div className="container py-16">
      <div className="max-w-3xl mx-auto">
        <div className="text-center mb-16">
          <h1 className="heading-display mb-4">About MarketWave</h1>
          <p className="text-lg text-[#6b7280] leading-relaxed">
            MarketWave is the trusted multi-country vehicle marketplace, connecting buyers with verified
            dealers and private sellers across Asia-Pacific and beyond.
          </p>
        </div>

        <div className="glass-card p-8 mb-12">
          <h2 className="text-xl font-bold text-[#0f172a] mb-4">Our Mission</h2>
          <p className="text-[#6b7280] leading-relaxed mb-4">
            We believe buying or selling a vehicle should be transparent, efficient, and safe. MarketWave
            was built to remove the friction from automotive transactions — whether you're a first-time buyer,
            a seasoned collector, or a professional dealership.
          </p>
          <p className="text-[#6b7280] leading-relaxed">
            Our platform supports the entire journey: finding the right vehicle through advanced search and
            AI-powered recommendations, communicating directly with sellers, managing preorders, and even
            participating in live auctions.
          </p>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-5 mb-12">
          {values.map((v) => (
            <div key={v.title} className="glass-card p-6">
              <div className="w-10 h-10 rounded-xl bg-[#e8f0fe] flex items-center justify-center mb-4">
                <v.icon className="w-5 h-5 text-[#1a56db]" />
              </div>
              <h3 className="text-base font-semibold text-[#0f172a] mb-2">{v.title}</h3>
              <p className="text-sm text-[#6b7280] leading-relaxed">{v.description}</p>
            </div>
          ))}
        </div>

        <div className="glass-card p-8 bg-gradient-to-br from-[#1a56db]/8 to-[#e8f0fe]/50" id="careers">
          <h2 className="text-xl font-bold text-[#0f172a] mb-3">Join Our Team</h2>
          <p className="text-[#6b7280] mb-5 leading-relaxed">
            We&apos;re always looking for talented engineers, designers, and marketplace specialists to help
            us build the future of automotive commerce.
          </p>
          <a href="mailto:careers@marketwave.com" className="text-[#1a56db] font-medium hover:underline">
            careers@marketwave.com
          </a>
        </div>
      </div>
    </div>
  );
}
