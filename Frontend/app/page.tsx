'use client';

import Link from 'next/link';
import Image from 'next/image';
import { useState, Suspense } from 'react';
import { useRouter } from 'next/navigation';
import { useQuery } from '@tanstack/react-query';
import {
  Search, MapPin, ArrowRight, Car, Truck, Bus, Bike,
  ShieldCheck, Zap, Globe, Star, TrendingUp, ChevronRight,
  Users, BarChart3, Award,
} from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Select } from '@/components/ui/select';
import { VehicleCard } from '@/components/vehicle/vehicle-card';
import { CardSkeleton } from '@/components/ui/loading';
import { vehicleApi } from '@/lib/api/vehicles';
import { formatCurrency } from '@/lib/utils/format';
import { cn } from '@/lib/utils/cn';

const categories = [
  { id: 1, name: 'Cars', icon: Car, href: '/vehicles?categoryId=1' },
  { id: 3, name: 'Trucks', icon: Truck, href: '/vehicles?categoryId=3' },
  { id: 6, name: 'Buses', icon: Bus, href: '/vehicles?categoryId=6' },
  { id: 5, name: 'Motorcycles', icon: Bike, href: '/vehicles?categoryId=5' },
];

const features = [
  {
    icon: ShieldCheck,
    title: 'Verified Sellers',
    description: 'All sellers and dealerships are verified for your safety.',
  },
  {
    icon: Globe,
    title: 'Multi-Country',
    description: 'Browse vehicles from Sri Lanka, Maldives, Singapore, and more.',
  },
  {
    icon: Zap,
    title: 'Instant Alerts',
    description: 'Post a wanted request and get matched when the right vehicle arrives.',
  },
];

const stats = [
  { label: 'Active Listings', value: '12,000+', icon: Car },
  { label: 'Verified Sellers', value: '3,400+', icon: Users },
  { label: 'Monthly Buyers', value: '85,000+', icon: BarChart3 },
  { label: 'Countries', value: '6', icon: Globe },
];

export default function Home() {
  const router = useRouter();
  const [searchQuery, setSearchQuery] = useState('');
  const [country, setCountry] = useState('LK');

  const { data: featured = [], isLoading } = useQuery({
    queryKey: ['ads', 'featured', country],
    queryFn: () => vehicleApi.getFeatured(country),
    staleTime: 5 * 60 * 1000,
  });

  function handleSearch(e: React.FormEvent) {
    e.preventDefault();
    const params = new URLSearchParams();
    if (searchQuery) params.set('q', searchQuery);
    if (country) params.set('country', country);
    router.push(`/vehicles?${params.toString()}`);
  }

  return (
    <div>
      {/* ── Hero ──────────────────────────────────────────────────────────── */}
      <section className="relative overflow-hidden py-20 md:py-28">
        {/* Background blobs */}
        <div className="absolute inset-0 pointer-events-none">
          <div className="absolute -top-24 -left-24 w-96 h-96 bg-[#1a56db]/8 rounded-full blur-3xl" />
          <div className="absolute top-1/2 right-0 w-72 h-72 bg-[#6366f1]/6 rounded-full blur-3xl" />
          <div className="absolute bottom-0 left-1/3 w-80 h-80 bg-[#0891b2]/5 rounded-full blur-3xl" />
        </div>

        <div className="container relative">
          <div className="max-w-2xl">
            <div className="inline-flex items-center gap-2 px-3 py-1.5 rounded-full bg-[#e8f0fe] text-[#1a56db] text-xs font-medium mb-6">
              <Star className="w-3.5 h-3.5" />
              Trusted by 85,000+ monthly buyers
            </div>
            <h1 className="heading-display mb-5">
              Find Your Perfect<br />
              <span className="text-[#1a56db]">Vehicle</span> Today
            </h1>
            <p className="text-lg text-[#6b7280] mb-8 max-w-lg leading-relaxed">
              Browse thousands of verified listings from trusted dealers and private sellers across multiple countries.
            </p>

            {/* Search box */}
            <form
              onSubmit={handleSearch}
              className="glass-card p-3 flex flex-col sm:flex-row gap-2 mb-6 max-w-xl"
            >
              <Select
                value={country}
                onChange={(e) => setCountry(e.target.value)}
                className="sm:w-36 shrink-0"
              >
                <option value="LK">Sri Lanka</option>
                <option value="MV">Maldives</option>
                <option value="SG">Singapore</option>
                <option value="AU">Australia</option>
                <option value="GB">United Kingdom</option>
              </Select>
              <div className="flex-1">
                <Input
                  placeholder="Search brand, model, keyword..."
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                  icon={<Search className="w-4 h-4" />}
                />
              </div>
              <Button type="submit" size="md">
                <Search className="w-4 h-4" />
                Search
              </Button>
            </form>

            <div className="flex flex-wrap gap-3">
              <Link href="/vehicles?sort=latest" className="flex items-center gap-1.5 text-sm text-[#6b7280] hover:text-[#1a56db] transition-colors">
                <TrendingUp className="w-4 h-4" />
                Latest listings
              </Link>
              <Link href="/vehicles?priceMax=1000000&sort=price_asc" className="flex items-center gap-1.5 text-sm text-[#6b7280] hover:text-[#1a56db] transition-colors">
                <ArrowRight className="w-4 h-4" />
                Best deals
              </Link>
              <Link href="/stores" className="flex items-center gap-1.5 text-sm text-[#6b7280] hover:text-[#1a56db] transition-colors">
                <Award className="w-4 h-4" />
                Top dealers
              </Link>
            </div>
          </div>
        </div>
      </section>

      {/* ── Stats ─────────────────────────────────────────────────────────── */}
      <section className="py-10 border-y border-black/[0.05]">
        <div className="container">
          <div className="grid grid-cols-2 md:grid-cols-4 gap-4 md:gap-6">
            {stats.map((stat) => (
              <div key={stat.label} className="text-center">
                <p className="text-2xl font-bold text-[#0f172a] tabular-nums">{stat.value}</p>
                <p className="text-sm text-[#6b7280] mt-0.5">{stat.label}</p>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* ── Categories ────────────────────────────────────────────────────── */}
      <section className="py-16">
        <div className="container">
          <div className="flex items-center justify-between mb-8">
            <div>
              <h2 className="heading-section">Browse by Category</h2>
              <p className="text-[#6b7280] mt-1.5 text-sm">Find exactly what you're looking for</p>
            </div>
            <Link href="/vehicles" className="flex items-center gap-1 text-sm text-[#1a56db] font-medium hover:underline">
              All categories <ChevronRight className="w-4 h-4" />
            </Link>
          </div>
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-4">
            {categories.map((cat) => (
              <Link
                key={cat.id}
                href={cat.href}
                className="glass-card p-6 flex flex-col items-center gap-3 group hover:shadow-lg transition-all"
              >
                <div className="w-12 h-12 rounded-xl bg-[#e8f0fe] flex items-center justify-center group-hover:bg-[#1a56db] transition-colors">
                  <cat.icon className="w-6 h-6 text-[#1a56db] group-hover:text-white transition-colors" />
                </div>
                <span className="text-sm font-medium text-[#374151]">{cat.name}</span>
              </Link>
            ))}
          </div>
        </div>
      </section>

      {/* ── Featured Listings ─────────────────────────────────────────────── */}
      <section className="py-16">
        <div className="container">
          <div className="flex items-center justify-between mb-8">
            <div>
              <h2 className="heading-section">Featured Listings</h2>
              <p className="text-[#6b7280] mt-1.5 text-sm">Hand-picked vehicles from trusted sellers</p>
            </div>
            <Link href="/vehicles" className="flex items-center gap-1 text-sm text-[#1a56db] font-medium hover:underline">
              View all <ChevronRight className="w-4 h-4" />
            </Link>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-5">
            {isLoading
              ? Array.from({ length: 6 }).map((_, i) => <CardSkeleton key={i} />)
              : featured.slice(0, 6).map((vehicle) => (
                  <VehicleCard key={vehicle.id} vehicle={vehicle} />
                ))}
          </div>

          {!isLoading && featured.length === 0 && (
            <div className="text-center py-12">
              <Car className="w-10 h-10 text-[#d1d5db] mx-auto mb-3" />
              <p className="text-sm text-[#9ca3af]">No featured listings yet. Be the first to post!</p>
              <Link href="/seller/ads/create" className="mt-4 inline-flex">
                <Button size="md">Post Your Vehicle</Button>
              </Link>
            </div>
          )}
        </div>
      </section>

      {/* ── Features ──────────────────────────────────────────────────────── */}
      <section className="py-16 border-t border-black/[0.05]">
        <div className="container">
          <div className="text-center mb-12">
            <h2 className="heading-section">Why Choose MarketWave?</h2>
            <p className="text-[#6b7280] mt-2 text-sm max-w-md mx-auto">
              Built for buyers and sellers who want a seamless, secure experience.
            </p>
          </div>
          <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
            {features.map((f) => (
              <div key={f.title} className="glass-card p-6">
                <div className="w-11 h-11 rounded-xl bg-[#e8f0fe] flex items-center justify-center mb-4">
                  <f.icon className="w-5 h-5 text-[#1a56db]" />
                </div>
                <h3 className="text-base font-semibold text-[#0f172a] mb-2">{f.title}</h3>
                <p className="text-sm text-[#6b7280] leading-relaxed">{f.description}</p>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* ── CTA Dealer ────────────────────────────────────────────────────── */}
      <section className="py-16">
        <div className="container">
          <div className="glass-card p-8 md:p-12 bg-gradient-to-br from-[#1a56db]/8 to-[#6366f1]/5">
            <div className="max-w-xl">
              <div className="w-11 h-11 rounded-xl bg-[#1a56db]/10 flex items-center justify-center mb-5">
                <Award className="w-5 h-5 text-[#1a56db]" />
              </div>
              <h2 className="heading-section mb-3">Are you a dealer?</h2>
              <p className="text-[#6b7280] text-sm leading-relaxed mb-6">
                Set up your branded store page, manage your inventory, receive preorders, and grow your business on MarketWave.
              </p>
              <div className="flex flex-wrap gap-3">
                <Link href="/register?role=SELLER">
                  <Button size="lg">Open Your Store</Button>
                </Link>
                <Link href="/about#dealers">
                  <Button variant="outline" size="lg">Learn More</Button>
                </Link>
              </div>
            </div>
          </div>
        </div>
      </section>
    </div>
  );
}
