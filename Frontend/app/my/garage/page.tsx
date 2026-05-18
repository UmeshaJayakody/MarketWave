'use client';

import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { Plus, Wrench, Trash2, TrendingUp, Calendar, Gauge } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Select } from '@/components/ui/select';
import { Modal } from '@/components/ui/modal';
import { Card, CardContent } from '@/components/ui/card';
import { EmptyState } from '@/components/ui/empty-state';
import { Skeleton } from '@/components/ui/loading';
import { garageApi } from '@/lib/api/garage';
import { vehicleApi } from '@/lib/api/vehicles';
import { formatCurrency } from '@/lib/utils/format';

const schema = z.object({
  brandId: z.coerce.number().optional(),
  modelId: z.coerce.number().optional(),
  year: z.coerce.number().optional(),
  mileage: z.coerce.number().optional(),
  color: z.string().optional(),
  notes: z.string().optional(),
  currency: z.string().optional(),
});
type FormData = z.infer<typeof schema>;

export default function GaragePage() {
  const qc = useQueryClient();
  const [addOpen, setAddOpen] = useState(false);
  const { data: items = [], isLoading } = useQuery({ queryKey: ['garage'], queryFn: garageApi.getItems });
  const { data: brands } = useQuery({ queryKey: ['brands'], queryFn: vehicleApi.getBrands, staleTime: Infinity });

  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  const { register, handleSubmit, watch, reset, formState: { errors } } = useForm<FormData>({ resolver: zodResolver(schema) as any });
  const brandId = watch('brandId');
  const { data: models } = useQuery({ queryKey: ['models', brandId], queryFn: () => vehicleApi.getModels(brandId!), enabled: !!brandId });

  const addMutation = useMutation({
    mutationFn: garageApi.create,
    onSuccess: () => { toast.success('Vehicle added to garage'); qc.invalidateQueries({ queryKey: ['garage'] }); setAddOpen(false); reset(); },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => garageApi.delete(id),
    onSuccess: () => { toast.success('Removed'); qc.invalidateQueries({ queryKey: ['garage'] }); },
  });

  const estimateMutation = useMutation({
    mutationFn: (id: string) => garageApi.estimate(id),
    onSuccess: () => { toast.success('Price estimated!'); qc.invalidateQueries({ queryKey: ['garage'] }); },
  });

  return (
    <div className="container py-8">
      <div className="flex items-center justify-between mb-6">
        <div>
          <h1 className="text-xl font-bold text-[#0f172a]">My Garage</h1>
          <p className="text-sm text-[#6b7280] mt-0.5">Track your vehicles and estimate their market value</p>
        </div>
        <Button onClick={() => setAddOpen(true)}>
          <Plus className="w-4 h-4" />
          Add Vehicle
        </Button>
      </div>

      {isLoading ? (
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          {Array.from({ length: 3 }).map((_, i) => (
            <div key={i} className="glass-card p-5"><Skeleton className="h-24 w-full" /></div>
          ))}
        </div>
      ) : items.length === 0 ? (
        <EmptyState
          icon={<Wrench className="w-7 h-7 text-[#1a56db]/60" />}
          title="Your garage is empty"
          description="Add your vehicles to track them and estimate their market value."
          action={<Button onClick={() => setAddOpen(true)}><Plus className="w-4 h-4" />Add Vehicle</Button>}
        />
      ) : (
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          {items.map((item) => (
            <Card key={item.id}>
              <CardContent className="p-5">
                <div className="flex items-start justify-between mb-3">
                  <div>
                    <p className="font-semibold text-[#0f172a]">
                      {item.brand?.name} {item.model?.name}
                    </p>
                    <div className="flex gap-3 mt-1">
                      {item.year && (
                        <span className="flex items-center gap-1 text-xs text-[#6b7280]">
                          <Calendar className="w-3.5 h-3.5" />{item.year}
                        </span>
                      )}
                      {item.mileage && (
                        <span className="flex items-center gap-1 text-xs text-[#6b7280]">
                          <Gauge className="w-3.5 h-3.5" />{item.mileage.toLocaleString()} km
                        </span>
                      )}
                    </div>
                  </div>
                  <button
                    onClick={() => deleteMutation.mutate(item.id)}
                    className="p-1.5 text-[#6b7280] hover:text-red-500 hover:bg-red-50 rounded-[6px]"
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                </div>

                {item.estimatedPrice ? (
                  <div className="p-3 bg-[#f0f4ff] rounded-[8px] mb-3">
                    <p className="text-[10px] text-[#6b7280] uppercase tracking-wide">Est. Market Value</p>
                    <p className="text-lg font-bold text-[#1a56db] tabular-nums">
                      {formatCurrency(item.estimatedPrice, item.currency ?? 'LKR')}
                    </p>
                    {item.lastEstimatedAt && (
                      <p className="text-[10px] text-[#9ca3af] mt-0.5">
                        Updated {new Date(item.lastEstimatedAt).toLocaleDateString()}
                      </p>
                    )}
                  </div>
                ) : null}

                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => estimateMutation.mutate(item.id)}
                  loading={estimateMutation.isPending}
                  className="w-full"
                >
                  <TrendingUp className="w-3.5 h-3.5" />
                  {item.estimatedPrice ? 'Re-estimate Value' : 'Estimate Value'}
                </Button>
              </CardContent>
            </Card>
          ))}
        </div>
      )}

      <Modal isOpen={addOpen} onClose={() => setAddOpen(false)} title="Add Vehicle"
        footer={
          <Button form="garage-form" type="submit" loading={addMutation.isPending}>
            Add to Garage
          </Button>
        }
      >
        <form id="garage-form" onSubmit={handleSubmit((d) => addMutation.mutate(d))} className="space-y-3">
          <div className="grid grid-cols-2 gap-3">
            <div>
              <Label>Brand</Label>
              <Select {...register('brandId')} className="mt-1.5">
                <option value="">Select brand</option>
                {brands?.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
              </Select>
            </div>
            <div>
              <Label>Model</Label>
              <Select {...register('modelId')} disabled={!brandId} className="mt-1.5">
                <option value="">Select model</option>
                {models?.map((m) => <option key={m.id} value={m.id}>{m.name}</option>)}
              </Select>
            </div>
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <Label>Year</Label>
              <Input type="number" placeholder="2020" {...register('year')} className="mt-1.5" />
            </div>
            <div>
              <Label>Mileage (km)</Label>
              <Input type="number" placeholder="45000" {...register('mileage')} className="mt-1.5" />
            </div>
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <Label>Color</Label>
              <Input placeholder="White" {...register('color')} className="mt-1.5" />
            </div>
            <div>
              <Label>Currency</Label>
              <Select {...register('currency')} className="mt-1.5">
                <option value="LKR">LKR</option>
                <option value="USD">USD</option>
                <option value="SGD">SGD</option>
              </Select>
            </div>
          </div>
          <div>
            <Label>Notes</Label>
            <Input placeholder="Any notes about the vehicle..." {...register('notes')} className="mt-1.5" />
          </div>
        </form>
      </Modal>
    </div>
  );
}
