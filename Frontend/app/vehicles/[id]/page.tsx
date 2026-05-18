'use client';

import { use, useState } from 'react';
import Link from 'next/link';
import Image from 'next/image';
import { useRouter } from 'next/navigation';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import {
  ArrowLeft, Car, Calendar, Gauge, Fuel, Settings2, MapPin,
  Heart, MessageSquare, Store, User, ShoppingBag, ChevronLeft,
  ChevronRight, Edit, Trash2, Eye, Share2,
} from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Card, CardContent } from '@/components/ui/card';
import { Badge, StatusBadge } from '@/components/ui/badge';
import { Modal } from '@/components/ui/modal';
import { LoadingPage } from '@/components/ui/loading';
import { vehicleApi } from '@/lib/api/vehicles';
import { chatApi } from '@/lib/api/chat';
import { preorderApi } from '@/lib/api/preorders';
import { useAuthStore } from '@/lib/store/auth-store';
import { formatCurrency } from '@/lib/utils/format';
import { cn } from '@/lib/utils/cn';

export default function VehicleDetailPage({ params }: { params: Promise<{ id: string }> }) {
  const { id } = use(params);
  const router = useRouter();
  const qc = useQueryClient();
  const { user, isAuthenticated } = useAuthStore();
  const [activeImg, setActiveImg] = useState(0);
  const [preorderOpen, setPreorderOpen] = useState(false);
  const [deleteOpen, setDeleteOpen] = useState(false);
  const [preorderForm, setPreorderForm] = useState({
    message: '', customerName: '', customerEmail: '', customerPhone: '',
    budgetMin: '', budgetMax: '',
  });

  const { data: vehicle, isLoading } = useQuery({
    queryKey: ['ads', id],
    queryFn: () => vehicleApi.getById(id),
  });

  const { data: likeStatus } = useQuery({
    queryKey: ['ads', id, 'like'],
    queryFn: () => vehicleApi.getLikeStatus(id),
    enabled: isAuthenticated,
  });

  const likeMutation = useMutation({
    mutationFn: () => likeStatus?.liked ? vehicleApi.unlike(id) : vehicleApi.like(id),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['ads', id, 'like'] }),
  });

  const contactMutation = useMutation({
    mutationFn: () => chatApi.getOrCreateConversation(vehicle?.ownerId ?? '', id),
    onSuccess: (conv) => router.push(`/my/chats/${conv.id}`),
    onError: () => {
      if (!isAuthenticated) router.push('/login?redirect=/vehicles/' + id);
    },
  });

  const preorderMutation = useMutation({
    mutationFn: () => preorderApi.create({
      adId: id,
      message: preorderForm.message,
      customerName: preorderForm.customerName || undefined,
      customerEmail: preorderForm.customerEmail || undefined,
      customerPhone: preorderForm.customerPhone || undefined,
      budgetMin: preorderForm.budgetMin ? Number(preorderForm.budgetMin) : undefined,
      budgetMax: preorderForm.budgetMax ? Number(preorderForm.budgetMax) : undefined,
      currency: vehicle?.currency,
    }),
    onSuccess: () => {
      toast.success('Preorder submitted! The seller will contact you.');
      setPreorderOpen(false);
      setPreorderForm({ message: '', customerName: '', customerEmail: '', customerPhone: '', budgetMin: '', budgetMax: '' });
    },
    onError: () => toast.error('Failed to submit preorder. Please try again.'),
  });

  const deleteMutation = useMutation({
    mutationFn: () => vehicleApi.delete(id),
    onSuccess: () => { toast.success('Ad deleted'); router.push('/vehicles'); },
  });

  if (isLoading) return <LoadingPage />;
  if (!vehicle) return null;

  const media = vehicle.media ?? [];
  const isOwner = user?.id === vehicle.ownerId;
  const specs = [
    { label: 'Year', value: vehicle.year, icon: Calendar },
    { label: 'Mileage', value: vehicle.mileage !== undefined ? `${vehicle.mileage.toLocaleString()} km` : '—', icon: Gauge },
    { label: 'Fuel', value: vehicle.fuelType ?? '—', icon: Fuel },
    { label: 'Transmission', value: vehicle.transmission ?? '—', icon: Settings2 },
    { label: 'Condition', value: vehicle.condition, icon: Car },
    { label: 'Location', value: [vehicle.city, vehicle.country].filter(Boolean).join(', '), icon: MapPin },
  ];

  return (
    <div className="container py-8">
      <Link href="/vehicles" className="inline-flex items-center gap-1.5 text-sm text-[#6b7280] hover:text-[#374151] mb-6 transition-colors">
        <ArrowLeft className="w-4 h-4" />
        Back to listings
      </Link>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Left: Gallery + Details */}
        <div className="lg:col-span-2 space-y-5">
          {/* Gallery */}
          <div className="glass-card overflow-hidden">
            <div className="aspect-[16/10] bg-[#f0f4ff] relative">
              {media.length > 0 ? (
                <>
                  <Image
                    src={media[activeImg]?.url}
                    alt={`${vehicle.title} - photo ${activeImg + 1}`}
                    fill
                    className="object-cover"
                    sizes="(max-width: 1024px) 100vw, 66vw"
                    priority
                  />
                  {media.length > 1 && (
                    <>
                      <button
                        onClick={() => setActiveImg((i) => (i - 1 + media.length) % media.length)}
                        className="absolute left-3 top-1/2 -translate-y-1/2 w-9 h-9 bg-white/80 backdrop-blur rounded-full flex items-center justify-center shadow"
                      >
                        <ChevronLeft className="w-4 h-4" />
                      </button>
                      <button
                        onClick={() => setActiveImg((i) => (i + 1) % media.length)}
                        className="absolute right-3 top-1/2 -translate-y-1/2 w-9 h-9 bg-white/80 backdrop-blur rounded-full flex items-center justify-center shadow"
                      >
                        <ChevronRight className="w-4 h-4" />
                      </button>
                    </>
                  )}
                  <div className="absolute bottom-3 left-1/2 -translate-x-1/2 flex gap-1">
                    {media.map((_, i) => (
                      <button
                        key={i}
                        onClick={() => setActiveImg(i)}
                        className={cn('w-1.5 h-1.5 rounded-full transition-all', i === activeImg ? 'bg-white w-4' : 'bg-white/50')}
                      />
                    ))}
                  </div>
                </>
              ) : (
                <div className="absolute inset-0 flex items-center justify-center">
                  <Car className="w-20 h-20 text-[#d1d5db]" />
                </div>
              )}
              <div className="absolute top-3 left-3">
                <StatusBadge status={vehicle.status} />
              </div>
            </div>
            {/* Thumbnail strip */}
            {media.length > 1 && (
              <div className="flex gap-2 p-3 overflow-x-auto">
                {media.map((m, i) => (
                  <button
                    key={m.id}
                    onClick={() => setActiveImg(i)}
                    className={cn(
                      'shrink-0 w-16 h-12 rounded-[6px] overflow-hidden ring-2 transition-all',
                      i === activeImg ? 'ring-[#1a56db]' : 'ring-transparent opacity-60 hover:opacity-100'
                    )}
                  >
                    <img src={m.url} alt="" className="w-full h-full object-cover" />
                  </button>
                ))}
              </div>
            )}
          </div>

          {/* Info card */}
          <div className="glass-card p-6">
            <div className="flex items-start justify-between gap-4 mb-4">
              <div>
                <p className="text-xs text-[#6b7280] mb-1">{vehicle.brand?.name} {vehicle.model?.name}</p>
                <h1 className="text-2xl font-bold text-[#0f172a]">{vehicle.title}</h1>
              </div>
              <div className="flex gap-2">
                <button
                  onClick={() => navigator.share?.({ title: vehicle.title, url: window.location.href })}
                  className="w-9 h-9 flex items-center justify-center rounded-[8px] border border-black/[0.08] text-[#6b7280] hover:text-[#374151] hover:bg-black/[0.04]"
                >
                  <Share2 className="w-4 h-4" />
                </button>
                {isOwner && (
                  <>
                    <Link href={`/vehicles/${id}/edit`}>
                      <button className="w-9 h-9 flex items-center justify-center rounded-[8px] border border-black/[0.08] text-[#6b7280] hover:text-[#374151] hover:bg-black/[0.04]">
                        <Edit className="w-4 h-4" />
                      </button>
                    </Link>
                    <button
                      onClick={() => setDeleteOpen(true)}
                      className="w-9 h-9 flex items-center justify-center rounded-[8px] border border-red-200 text-red-500 hover:bg-red-50"
                    >
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </>
                )}
              </div>
            </div>

            {vehicle.description && (
              <p className="text-sm text-[#6b7280] leading-relaxed mb-6">{vehicle.description}</p>
            )}

            {/* Specs grid */}
            <div className="grid grid-cols-2 sm:grid-cols-3 gap-3">
              {specs.map((s) => (
                <div key={s.label} className="flex items-center gap-2.5 p-3 bg-[#f8fafc] rounded-[10px] border border-black/[0.05]">
                  <s.icon className="w-4 h-4 text-[#1a56db] shrink-0" />
                  <div className="min-w-0">
                    <p className="text-[10px] text-[#9ca3af] uppercase tracking-wide">{s.label}</p>
                    <p className="text-sm font-semibold text-[#0f172a] truncate">{String(s.value)}</p>
                  </div>
                </div>
              ))}
            </div>

            {vehicle.views !== undefined && (
              <p className="flex items-center gap-1 text-xs text-[#9ca3af] mt-4">
                <Eye className="w-3.5 h-3.5" />
                {vehicle.views} views
              </p>
            )}
          </div>
        </div>

        {/* Right: Price + actions */}
        <div className="lg:col-span-1 space-y-4">
          <div className="glass-card p-5 sticky top-24">
            <p className="text-[10px] text-[#9ca3af] uppercase tracking-wide mb-1">Price</p>
            <p className="text-3xl font-bold text-[#1a56db] tabular-nums mb-1">
              {formatCurrency(vehicle.price, vehicle.currency)}
            </p>
            <p className="text-xs text-[#9ca3af] mb-5">
              Negotiable · {vehicle.condition === 'NEW' ? 'Brand new' : 'Pre-owned'}
            </p>

            <div className="space-y-2.5">
              <Button
                className="w-full"
                onClick={() => {
                  if (!isAuthenticated) { router.push('/login?redirect=/vehicles/' + id); return; }
                  contactMutation.mutate();
                }}
                loading={contactMutation.isPending}
              >
                <MessageSquare className="w-4 h-4" />
                Contact Seller
              </Button>

              {vehicle.isPreorderEnabled && (
                <Button variant="secondary" className="w-full" onClick={() => {
                  if (!isAuthenticated) { router.push('/login?redirect=/vehicles/' + id); return; }
                  setPreorderOpen(true);
                }}>
                  <ShoppingBag className="w-4 h-4" />
                  Submit Preorder
                </Button>
              )}

              <button
                onClick={() => {
                  if (!isAuthenticated) { router.push('/login?redirect=/vehicles/' + id); return; }
                  likeMutation.mutate();
                }}
                className={cn(
                  'w-full flex items-center justify-center gap-2 h-10 rounded-[10px] text-sm font-medium border transition-all',
                  likeStatus?.liked
                    ? 'bg-red-50 text-red-500 border-red-200 hover:bg-red-100'
                    : 'bg-white/70 text-[#374151] border-black/[0.10] hover:bg-white'
                )}
              >
                <Heart className={cn('w-4 h-4', likeStatus?.liked && 'fill-red-500')} />
                {likeStatus?.liked ? 'Saved' : 'Save'} · {likeStatus?.count ?? 0}
              </button>
            </div>

            {/* Seller info */}
            <div className="mt-5 pt-5 border-t border-black/[0.06]">
              <p className="text-xs font-medium text-[#6b7280] mb-3">
                {vehicle.store ? 'Dealership' : 'Private Seller'}
              </p>
              {vehicle.store ? (
                <Link href={`/stores/${vehicle.store.slug}`} className="flex items-center gap-2 hover:text-[#1a56db]">
                  <div className="w-8 h-8 bg-[#e8f0fe] rounded-full flex items-center justify-center">
                    <Store className="w-4 h-4 text-[#1a56db]" />
                  </div>
                  <div>
                    <p className="text-sm font-semibold text-[#0f172a]">{vehicle.store.name}</p>
                    <p className="text-xs text-[#6b7280]">{vehicle.store.city}</p>
                  </div>
                </Link>
              ) : (
                <div className="flex items-center gap-2">
                  <div className="w-8 h-8 bg-[#f0f4ff] rounded-full flex items-center justify-center">
                    <User className="w-4 h-4 text-[#6b7280]" />
                  </div>
                  <div>
                    <p className="text-sm font-semibold text-[#0f172a]">Private Seller</p>
                    <p className="text-xs text-[#6b7280]">{vehicle.city}</p>
                  </div>
                </div>
              )}
            </div>
          </div>
        </div>
      </div>

      {/* Preorder modal */}
      <Modal
        isOpen={preorderOpen}
        onClose={() => setPreorderOpen(false)}
        title="Submit Preorder"
        description={`Express your interest in "${vehicle.title}". The seller will review and contact you.`}
        footer={
          <>
            <Button variant="outline" onClick={() => setPreorderOpen(false)}>Cancel</Button>
            <Button
              loading={preorderMutation.isPending}
              disabled={!preorderForm.message.trim()}
              onClick={() => preorderMutation.mutate()}
            >
              Submit Preorder
            </Button>
          </>
        }
      >
        <div className="space-y-3">
          <div>
            <label className="block text-xs font-medium text-[#374151] mb-1">Message <span className="text-red-500">*</span></label>
            <textarea
              className="w-full rounded-[8px] border border-black/[0.12] px-3 py-2 text-sm resize-none focus:outline-none focus:ring-2 focus:ring-[#1a56db]/30"
              rows={3}
              placeholder="Describe what you're looking for..."
              value={preorderForm.message}
              onChange={(e) => setPreorderForm((f) => ({ ...f, message: e.target.value }))}
            />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-medium text-[#374151] mb-1">Your Name</label>
              <input
                className="w-full rounded-[8px] border border-black/[0.12] px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-[#1a56db]/30"
                placeholder="Optional"
                value={preorderForm.customerName}
                onChange={(e) => setPreorderForm((f) => ({ ...f, customerName: e.target.value }))}
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-[#374151] mb-1">Phone</label>
              <input
                className="w-full rounded-[8px] border border-black/[0.12] px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-[#1a56db]/30"
                placeholder="Optional"
                value={preorderForm.customerPhone}
                onChange={(e) => setPreorderForm((f) => ({ ...f, customerPhone: e.target.value }))}
              />
            </div>
          </div>
          <div>
            <label className="block text-xs font-medium text-[#374151] mb-1">Email</label>
            <input
              type="email"
              className="w-full rounded-[8px] border border-black/[0.12] px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-[#1a56db]/30"
              placeholder="Optional"
              value={preorderForm.customerEmail}
              onChange={(e) => setPreorderForm((f) => ({ ...f, customerEmail: e.target.value }))}
            />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-medium text-[#374151] mb-1">Budget Min ({vehicle.currency})</label>
              <input
                type="number"
                className="w-full rounded-[8px] border border-black/[0.12] px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-[#1a56db]/30"
                placeholder="Optional"
                value={preorderForm.budgetMin}
                onChange={(e) => setPreorderForm((f) => ({ ...f, budgetMin: e.target.value }))}
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-[#374151] mb-1">Budget Max ({vehicle.currency})</label>
              <input
                type="number"
                className="w-full rounded-[8px] border border-black/[0.12] px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-[#1a56db]/30"
                placeholder="Optional"
                value={preorderForm.budgetMax}
                onChange={(e) => setPreorderForm((f) => ({ ...f, budgetMax: e.target.value }))}
              />
            </div>
          </div>
        </div>
      </Modal>

      {/* Delete confirm */}
      <Modal isOpen={deleteOpen} onClose={() => setDeleteOpen(false)} title="Delete this ad?"
        description="This action cannot be undone."
        footer={
          <>
            <Button variant="outline" onClick={() => setDeleteOpen(false)}>Cancel</Button>
            <Button variant="destructive" loading={deleteMutation.isPending} onClick={() => deleteMutation.mutate()}>
              Delete
            </Button>
          </>
        }
      >
        <p className="text-sm text-[#6b7280]">The listing and all associated media will be permanently removed.</p>
      </Modal>
    </div>
  );
}
