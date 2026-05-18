'use client';

import { useQuery } from '@tanstack/react-query';
import Link from 'next/link';
import { Users, Car, Store, FileText, Tag, Package, FolderTree, BarChart3, ShieldAlert } from 'lucide-react';
import { StatCard } from '@/components/ui/stat-card';
import { Skeleton } from '@/components/ui/loading';
import { adminApi } from '@/lib/api/admin';

const sections = [
  { title: 'Users', description: 'Manage user accounts and roles', icon: Users, href: '/admin/users', color: 'bg-[#e8f0fe] text-[#1a56db]' },
  { title: 'Advertisements', description: 'Review and moderate listings', icon: Car, href: '/admin/ads', color: 'bg-[#dcfce7] text-[#059669]' },
  { title: 'Stores', description: 'Verify and manage dealers', icon: Store, href: '/admin/stores', color: 'bg-[#fdf4ff] text-[#7c3aed]' },
  { title: 'Blog', description: 'Create and publish articles', icon: FileText, href: '/admin/blog', color: 'bg-[#fff7ed] text-[#d97706]' },
  { title: 'Brands', description: 'Vehicle brands catalogue', icon: Tag, href: '/admin/brands', color: 'bg-[#fef2f2] text-[#e11d48]' },
  { title: 'Models', description: 'Vehicle model catalogue', icon: Car, href: '/admin/models', color: 'bg-[#f0fdfa] text-[#0891b2]' },
  { title: 'Body Types', description: 'Body type options', icon: Package, href: '/admin/body-types', color: 'bg-[#fefce8] text-[#ca8a04]' },
  { title: 'Categories', description: 'Ad category taxonomy', icon: FolderTree, href: '/admin/categories', color: 'bg-[#eff6ff] text-[#3b82f6]' },
];

export default function AdminDashboard() {
  const { data: stats, isLoading } = useQuery({
    queryKey: ['admin-stats'],
    queryFn: adminApi.getDashboardStats,
    staleTime: 60_000,
  });

  return (
    <div className="container py-8">
      <div className="flex items-center gap-3 mb-8">
        <div className="w-9 h-9 rounded-xl bg-[#e8f0fe] flex items-center justify-center">
          <ShieldAlert className="w-5 h-5 text-[#1a56db]" />
        </div>
        <div>
          <h1 className="text-xl font-bold text-[#0f172a]">Admin Dashboard</h1>
          <p className="text-sm text-[#6b7280]">Platform management and moderation</p>
        </div>
      </div>

      {/* Stats */}
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4 mb-8">
        {isLoading ? (
          Array.from({ length: 4 }).map((_, i) => <Skeleton key={i} className="h-28 rounded-[14px]" />)
        ) : (
          <>
            <StatCard
              icon={<Users className="w-5 h-5 text-[#1a56db]" />}
              title="Total Users"
              value={stats?.totalUsers ?? 0}
            />
            <StatCard
              icon={<Car className="w-5 h-5 text-[#059669]" />}
              title="Active Listings"
              value={stats?.activeAds ?? 0}
            />
            <StatCard
              icon={<Store className="w-5 h-5 text-[#7c3aed]" />}
              title="Verified Stores"
              value={stats?.verifiedStores ?? 0}
            />
            <StatCard
              icon={<BarChart3 className="w-5 h-5 text-[#d97706]" />}
              title="Monthly Revenue"
              value={`$${((stats?.monthlyRevenue ?? 0) / 100).toFixed(0)}`}
            />
          </>
        )}
      </div>

      {/* Sections grid */}
      <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 gap-4">
        {sections.map((s) => (
          <Link key={s.href} href={s.href}>
            <div className="glass-card p-5 group hover:shadow-lg transition-all duration-200 cursor-pointer h-full">
              <div className={`w-10 h-10 rounded-xl flex items-center justify-center mb-3 ${s.color}`}>
                <s.icon className="w-5 h-5" />
              </div>
              <h3 className="text-sm font-semibold text-[#0f172a] group-hover:text-[#1a56db] transition-colors mb-1">
                {s.title}
              </h3>
              <p className="text-xs text-[#9ca3af] leading-relaxed">{s.description}</p>
            </div>
          </Link>
        ))}
      </div>
    </div>
  );
}
