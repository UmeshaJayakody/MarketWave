'use client';

import Link from 'next/link';
import Image from 'next/image';
import { Car, MapPin, Calendar, Gauge, Store, Fuel, Settings2 } from 'lucide-react';
import { StatusBadge } from '@/components/ui/badge';
import type { VehicleAd } from '@/lib/types';
import { formatCurrency } from '@/lib/utils/format';
import { cn } from '@/lib/utils/cn';

interface VehicleCardProps {
  vehicle: VehicleAd;
  className?: string;
}

export function VehicleCard({ vehicle, className }: VehicleCardProps) {
  const primaryMedia = vehicle.media?.find((m) => m.mediaView === 'front') ?? vehicle.media?.[0];

  return (
    <Link href={`/vehicles/${vehicle.id}`} className="block group">
      <article className={cn('glass-card overflow-hidden', className)}>
        {/* Image */}
        <div className="aspect-[16/10] bg-[#f0f4ff] relative overflow-hidden">
          {primaryMedia ? (
            <Image
              src={primaryMedia.url}
              alt={vehicle.title}
              fill
              sizes="(max-width: 640px) 100vw, (max-width: 1024px) 50vw, 33vw"
              className="object-cover group-hover:scale-105 transition-transform duration-500"
            />
          ) : (
            <div className="absolute inset-0 flex items-center justify-center">
              <Car className="w-12 h-12 text-[#d1d5db]" />
            </div>
          )}
          {/* Status badge overlay */}
          <div className="absolute top-2.5 left-2.5">
            <StatusBadge status={vehicle.status} />
          </div>
          {vehicle.isBiddingEnabled && (
            <div className="absolute top-2.5 right-2.5 px-2 py-0.5 bg-[#d97706] text-white text-xs font-medium rounded-full">
              Auction
            </div>
          )}
        </div>

        {/* Content */}
        <div className="p-4">
          <div className="mb-2">
            <p className="text-xs text-[#6b7280] mb-0.5">
              {vehicle.brand?.name} {vehicle.model?.name}
            </p>
            <h3 className="text-sm font-semibold text-[#0f172a] line-clamp-2 leading-snug">
              {vehicle.title}
            </h3>
          </div>

          <div className="flex flex-wrap gap-x-3 gap-y-1.5 mb-3">
            <span className="flex items-center gap-1 text-xs text-[#6b7280]">
              <Calendar className="w-3.5 h-3.5" />
              {vehicle.year}
            </span>
            {vehicle.mileage !== undefined && (
              <span className="flex items-center gap-1 text-xs text-[#6b7280]">
                <Gauge className="w-3.5 h-3.5" />
                {vehicle.mileage.toLocaleString()} km
              </span>
            )}
            {vehicle.fuelType && (
              <span className="flex items-center gap-1 text-xs text-[#6b7280]">
                <Fuel className="w-3.5 h-3.5" />
                {vehicle.fuelType}
              </span>
            )}
            {vehicle.transmission && (
              <span className="flex items-center gap-1 text-xs text-[#6b7280]">
                <Settings2 className="w-3.5 h-3.5" />
                {vehicle.transmission}
              </span>
            )}
          </div>

          <div className="flex items-center gap-1 text-xs text-[#9ca3af] mb-3">
            <MapPin className="w-3.5 h-3.5 shrink-0" />
            {[vehicle.city, vehicle.country].filter(Boolean).join(', ')}
          </div>

          {vehicle.store && (
            <div className="flex items-center gap-1 text-xs text-[#1a56db] mb-3">
              <Store className="w-3.5 h-3.5" />
              <span className="font-medium">{vehicle.store.name}</span>
            </div>
          )}

          <div className="pt-3 border-t border-black/[0.06] flex items-center justify-between">
            <div>
              <p className="text-[10px] text-[#9ca3af] uppercase tracking-wide">Price</p>
              <p className="text-base font-bold text-[#1a56db] tabular-nums">
                {formatCurrency(vehicle.price, vehicle.currency)}
              </p>
            </div>
            <div className="flex gap-1.5">
              {vehicle.category && (
                <span className="text-[11px] px-2 py-0.5 bg-[#f0f4ff] text-[#1a56db] rounded-full font-medium">
                  {vehicle.category.name}
                </span>
              )}
            </div>
          </div>
        </div>
      </article>
    </Link>
  );
}
