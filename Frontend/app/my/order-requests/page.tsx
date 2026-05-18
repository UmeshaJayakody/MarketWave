'use client';

import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import { useForm } from 'react-hook-form';
import { Plus, ClipboardList, X } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Select } from '@/components/ui/select';
import { Modal } from '@/components/ui/modal';
import { StatusBadge } from '@/components/ui/badge';
import { EmptyState } from '@/components/ui/empty-state';
import { Skeleton } from '@/components/ui/loading';
import { orderApi } from '@/lib/api/orders';
import { vehicleApi } from '@/lib/api/vehicles';
import { formatCurrency } from '@/lib/utils/format';

export default function OrderRequestsPage() {
  const qc = useQueryClient();
  const [addOpen, setAddOpen] = useState(false);
  const { data, isLoading } = useQuery({ queryKey: ['my-orders'], queryFn: () => orderApi.getMyRequests() });
  const { data: brands } = useQuery({ queryKey: ['brands'], queryFn: vehicleApi.getBrands, staleTime: Infinity });
  const { data: categories } = useQuery({ queryKey: ['categories'], queryFn: vehicleApi.getCategories, staleTime: Infinity });

  const { register, handleSubmit, reset, watch } = useForm();
  const brandId = watch('brandId');
  const { data: models } = useQuery({ queryKey: ['models', brandId], queryFn: () => vehicleApi.getModels(brandId), enabled: !!brandId });

  const createMutation = useMutation({
    mutationFn: orderApi.create,
    onSuccess: () => { toast.success('Request posted!'); qc.invalidateQueries({ queryKey: ['my-orders'] }); setAddOpen(false); reset(); },
  });

  const cancelMutation = useMutation({
    mutationFn: orderApi.cancel,
    onSuccess: () => { toast.success('Request closed'); qc.invalidateQueries({ queryKey: ['my-orders'] }); },
  });

  const requests = data?.content ?? [];

  return (
    <div className="container py-8">
      <div className="flex items-center justify-between mb-6">
        <div>
          <h1 className="text-xl font-bold text-[#0f172a]">Order Requests</h1>
          <p className="text-sm text-[#6b7280] mt-0.5">Post what you want — get matched when it arrives</p>
        </div>
        <Button onClick={() => setAddOpen(true)}><Plus className="w-4 h-4" />New Request</Button>
      </div>

      {isLoading ? (
        <div className="space-y-3">{Array.from({ length: 3 }).map((_, i) => <Skeleton key={i} className="h-24 w-full rounded-[14px]" />)}</div>
      ) : requests.length === 0 ? (
        <EmptyState
          icon={<ClipboardList className="w-7 h-7 text-[#1a56db]/60" />}
          title="No order requests"
          description="Tell us what vehicle you want and we'll match you with listings."
          action={<Button onClick={() => setAddOpen(true)}><Plus className="w-4 h-4" />Post Request</Button>}
        />
      ) : (
        <div className="space-y-3">
          {requests.map((req) => (
            <div key={req.id} className="glass-card p-4 flex items-start justify-between gap-4">
              <div className="flex-1 min-w-0">
                <div className="flex items-center gap-2 mb-1">
                  <p className="text-sm font-semibold text-[#0f172a]">
                    {req.brand?.name ?? 'Any brand'} {req.model?.name ?? ''}
                    {req.yearMin || req.yearMax ? ` (${req.yearMin ?? '?'} – ${req.yearMax ?? '?'})` : ''}
                  </p>
                  <StatusBadge status={req.status} />
                </div>
                <div className="flex flex-wrap gap-3 text-xs text-[#6b7280]">
                  {req.category && <span>{req.category.name}</span>}
                  {(req.budgetMin || req.budgetMax) && (
                    <span>
                      Budget: {req.budgetMin ? formatCurrency(req.budgetMin, req.currency ?? 'USD') : '—'}
                      {' – '}
                      {req.budgetMax ? formatCurrency(req.budgetMax, req.currency ?? 'USD') : '—'}
                    </span>
                  )}
                  {req.country && <span>{req.country}{req.city ? `, ${req.city}` : ''}</span>}
                </div>
              </div>
              {req.status === 'OPEN' && (
                <button
                  onClick={() => cancelMutation.mutate(req.id)}
                  className="p-1.5 text-[#6b7280] hover:text-red-500 hover:bg-red-50 rounded-[6px] shrink-0"
                >
                  <X className="w-4 h-4" />
                </button>
              )}
            </div>
          ))}
        </div>
      )}

      <Modal isOpen={addOpen} onClose={() => setAddOpen(false)} title="Post Vehicle Request"
        description="Describe the vehicle you're looking for"
        footer={
          <Button form="order-form" type="submit" loading={createMutation.isPending}>Post Request</Button>
        }
      >
        <form id="order-form" onSubmit={handleSubmit((d) => createMutation.mutate(d))} className="space-y-3">
          <div className="grid grid-cols-2 gap-3">
            <div>
              <Label>Category</Label>
              <Select {...register('categoryId')} className="mt-1.5">
                <option value="">Any</option>
                {categories?.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
              </Select>
            </div>
            <div>
              <Label>Brand</Label>
              <Select {...register('brandId')} className="mt-1.5">
                <option value="">Any</option>
                {brands?.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
              </Select>
            </div>
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <Label>Model</Label>
              <Select {...register('modelId')} disabled={!brandId} className="mt-1.5">
                <option value="">Any</option>
                {models?.map((m) => <option key={m.id} value={m.id}>{m.name}</option>)}
              </Select>
            </div>
            <div>
              <Label>Country</Label>
              <Select {...register('country')} className="mt-1.5">
                <option value="">Any</option>
                <option value="LK">Sri Lanka</option>
                <option value="SG">Singapore</option>
              </Select>
            </div>
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <Label>Year from</Label>
              <Input type="number" placeholder="2018" {...register('yearMin')} className="mt-1.5" />
            </div>
            <div>
              <Label>Year to</Label>
              <Input type="number" placeholder="2024" {...register('yearMax')} className="mt-1.5" />
            </div>
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <Label>Min budget</Label>
              <Input type="number" placeholder="0" {...register('budgetMin')} className="mt-1.5" />
            </div>
            <div>
              <Label>Max budget</Label>
              <Input type="number" placeholder="5000000" {...register('budgetMax')} className="mt-1.5" />
            </div>
          </div>
          <div>
            <Label>Currency</Label>
            <Select {...register('currency')} className="mt-1.5">
              <option value="LKR">LKR</option>
              <option value="USD">USD</option>
              <option value="SGD">SGD</option>
            </Select>
          </div>
        </form>
      </Modal>
    </div>
  );
}
