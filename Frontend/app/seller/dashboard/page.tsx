'use client';

import Link from 'next/link';
import { useQuery } from '@tanstack/react-query';
import {
  Car, Eye, Heart, MessageSquare, ShoppingBag,
  PlusCircle, ArrowRight, TrendingUp, ListOrdered,
} from 'lucide-react';
import { StatCard } from '@/components/ui/stat-card';
import { Button } from '@/components/ui/button';
import { VehicleCard } from '@/components/vehicle/vehicle-card';
import { CardSkeleton, Skeleton } from '@/components/ui/loading';
import { authApi } from '@/lib/api/auth';
import { vehicleApi } from '@/lib/api/vehicles';
import { useAuthStore } from '@/lib/store/auth-store';
import { StatusBadge } from '@/components/ui/badge';
import { formatCurrency } from '@/lib/utils/format';
import type { DashboardStats } from '@/lib/types';

export default function SellerDashboardPage() {
  const { user } = useAuthStore();

  const { data: stats, isLoading: statsLoading } = useQuery<DashboardStats>({
    queryKey: ['dashboard'],
    queryFn: () => authApi.getDashboard(),
  });

  const { data: myAds, isLoading: adsLoading } = useQuery({
    queryKey: ['my-ads', { size: 6 }],
    queryFn: () => vehicleApi.getMyAds({ page: 0 }),
  });

  const statItems = [
    { title: 'Active Ads', value: stats?.activeAds ?? 0, icon: <Car className="w-5 h-5" />, variant: 'primary' as const },
    { title: 'Total Views', value: (stats?.totalViews ?? 0).toLocaleString(), icon: <Eye className="w-5 h-5" />, variant: 'default' as const },
    { title: 'Saved by Buyers', value: stats?.totalLikes ?? 0, icon: <Heart className="w-5 h-5" />, variant: 'default' as const },
    { title: 'Messages', value: stats?.totalMessages ?? 0, icon: <MessageSquare className="w-5 h-5" />, variant: 'default' as const },
    { title: 'Preorders', value: stats?.totalPreorders ?? 0, icon: <ShoppingBag className="w-5 h-5" />, variant: stats?.pendingPreorders ? 'warning' as const : 'default' as const },
    { title: 'Total Listings', value: stats?.totalAds ?? 0, icon: <ListOrdered className="w-5 h-5" />, variant: 'default' as const },
  ];

  return (
    <div className="container py-8">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 mb-8">
        <div>
          <h1 className="text-xl font-bold text-[#0f172a]">
            Good day, {user?.firstName}
          </h1>
          <p className="text-sm text-[#6b7280] mt-0.5">Here&apos;s your seller overview</p>
        </div>
        <Link href="/seller/ads/create">
          <Button>
            <PlusCircle className="w-4 h-4" />
            Post New Ad
          </Button>
        </Link>
      </div>

      {/* Stats grid */}
      <div className="grid grid-cols-2 md:grid-cols-3 gap-4 mb-8">
        {statsLoading
          ? Array.from({ length: 6 }).map((_, i) => (
              <div key={i} className="glass-card p-5">
                <Skeleton className="h-3 w-20 mb-3" />
                <Skeleton className="h-7 w-24" />
              </div>
            ))
          : statItems.map((s) => (
              <StatCard key={s.title} {...s} />
            ))}
      </div>

      {/* Quick actions */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4 mb-8">
        <Link href="/seller/ads" className="glass-card p-4 flex items-center gap-3 hover:shadow-lg transition-all group">
          <div className="w-9 h-9 bg-[#e8f0fe] rounded-[10px] flex items-center justify-center group-hover:bg-[#1a56db] transition-colors">
            <ListOrdered className="w-4 h-4 text-[#1a56db] group-hover:text-white transition-colors" />
          </div>
          <div>
            <p className="text-sm font-semibold text-[#0f172a]">My Listings</p>
            <p className="text-xs text-[#6b7280]">Manage your ads</p>
          </div>
          <ArrowRight className="w-4 h-4 text-[#9ca3af] ml-auto" />
        </Link>
        <Link href="/seller/preorders" className="glass-card p-4 flex items-center gap-3 hover:shadow-lg transition-all group">
          <div className="w-9 h-9 bg-[#e8f0fe] rounded-[10px] flex items-center justify-center group-hover:bg-[#1a56db] transition-colors">
            <ShoppingBag className="w-4 h-4 text-[#1a56db] group-hover:text-white transition-colors" />
          </div>
          <div>
            <p className="text-sm font-semibold text-[#0f172a]">Preorder Inbox</p>
            <p className="text-xs text-[#6b7280]">{stats?.pendingPreorders ?? 0} pending</p>
          </div>
          <ArrowRight className="w-4 h-4 text-[#9ca3af] ml-auto" />
        </Link>
        <Link href="/my/chats" className="glass-card p-4 flex items-center gap-3 hover:shadow-lg transition-all group">
          <div className="w-9 h-9 bg-[#e8f0fe] rounded-[10px] flex items-center justify-center group-hover:bg-[#1a56db] transition-colors">
            <MessageSquare className="w-4 h-4 text-[#1a56db] group-hover:text-white transition-colors" />
          </div>
          <div>
            <p className="text-sm font-semibold text-[#0f172a]">Messages</p>
            <p className="text-xs text-[#6b7280]">Buyer inquiries</p>
          </div>
          <ArrowRight className="w-4 h-4 text-[#9ca3af] ml-auto" />
        </Link>
      </div>

      {/* Recent ads */}
      <div>
        <div className="flex items-center justify-between mb-4">
          <h2 className="text-base font-semibold text-[#0f172a]">Recent Listings</h2>
          <Link href="/seller/ads" className="text-sm text-[#1a56db] hover:underline flex items-center gap-1">
            View all <ArrowRight className="w-3.5 h-3.5" />
          </Link>
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
          {adsLoading
            ? Array.from({ length: 3 }).map((_, i) => <CardSkeleton key={i} />)
            : (myAds?.content ?? []).slice(0, 3).map((ad) => (
                <VehicleCard key={ad.id} vehicle={ad} />
              ))}
        </div>
      </div>
    </div>
  );
}
