'use client';

import { useState } from 'react';
import { useRouter } from 'next/navigation';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { toast } from 'sonner';
import { useQuery, useMutation } from '@tanstack/react-query';
import {
  ArrowLeft, ArrowRight, Car, MapPin, DollarSign, Image as ImageIcon, Check
} from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Select } from '@/components/ui/select';
import { Textarea } from '@/components/ui/textarea';
import { vehicleApi } from '@/lib/api/vehicles';
import { storeApi } from '@/lib/api/stores';
import { cn } from '@/lib/utils/cn';

const FUEL_TYPES = ['PETROL', 'DIESEL', 'ELECTRIC', 'HYBRID', 'PLUG_IN_HYBRID', 'LPG', 'CNG'];
const TRANSMISSIONS = ['AUTOMATIC', 'MANUAL', 'CVT', 'SEMI_AUTOMATIC'];
const CONDITIONS = ['NEW', 'USED', 'CERTIFIED_PRE_OWNED'];
const CURRENCIES = ['LKR', 'USD', 'EUR', 'SGD', 'AUD', 'GBP'];

const schema = z.object({
  title: z.string().min(5, 'Title must be at least 5 characters').max(255),
  description: z.string().optional(),
  brandId: z.coerce.number().min(1, 'Select a brand'),
  modelId: z.coerce.number().min(1, 'Select a model'),
  bodyTypeId: z.coerce.number().optional(),
  categoryId: z.coerce.number().optional(),
  year: z.coerce.number().min(1980).max(new Date().getFullYear() + 1),
  mileage: z.coerce.number().min(0).optional(),
  fuelType: z.string().optional(),
  transmission: z.string().optional(),
  condition: z.string().min(1, 'Select condition'),
  price: z.coerce.number().min(1, 'Price is required'),
  currency: z.string().min(1, 'Select currency'),
  country: z.string().min(1, 'Select country'),
  city: z.string().optional(),
  address: z.string().optional(),
  storeId: z.string().optional(),
  isPreorderEnabled: z.boolean().optional(),
  isBiddingEnabled: z.boolean().optional(),
});
type FormData = z.infer<typeof schema>;

const STEPS = [
  { id: 1, label: 'Basic Info', icon: Car },
  { id: 2, label: 'Specifications', icon: Car },
  { id: 3, label: 'Location & Price', icon: MapPin },
  { id: 4, label: 'Review', icon: Check },
];

export default function CreateAdPage() {
  const router = useRouter();
  const [step, setStep] = useState(1);

  const { register, handleSubmit, watch, formState: { errors }, trigger } = useForm<FormData>({
    // eslint-disable-next-line @typescript-eslint/no-explicit-any
    resolver: zodResolver(schema) as any,
    defaultValues: { condition: 'USED', currency: 'LKR', country: 'LK', isPreorderEnabled: false, isBiddingEnabled: false },
  });

  const brandId = watch('brandId');
  const { data: brands } = useQuery({ queryKey: ['brands'], queryFn: vehicleApi.getBrands, staleTime: Infinity });
  const { data: models } = useQuery({ queryKey: ['models', brandId], queryFn: () => vehicleApi.getModels(brandId), enabled: !!brandId, staleTime: Infinity });
  const { data: categories } = useQuery({ queryKey: ['categories'], queryFn: vehicleApi.getCategories, staleTime: Infinity });
  const { data: bodyTypes } = useQuery({ queryKey: ['bodyTypes'], queryFn: vehicleApi.getBodyTypes, staleTime: Infinity });
  const { data: myStores } = useQuery({ queryKey: ['my-stores'], queryFn: storeApi.getMyStores });

  const createMutation = useMutation({
    mutationFn: vehicleApi.create,
    onSuccess: (ad) => { toast.success('Ad created! Add photos next.'); router.push(`/vehicles/${ad.id}/edit`); },
    onError: () => toast.error('Failed to create ad. Please try again.'),
  });

  async function nextStep() {
    const stepFields: Record<number, (keyof FormData)[]> = {
      1: ['title', 'brandId', 'modelId', 'categoryId'],
      2: ['year', 'condition', 'mileage'],
      3: ['price', 'currency', 'country'],
    };
    const valid = await trigger(stepFields[step]);
    if (valid) setStep((s) => s + 1);
  }

  return (
    <div className="container py-8 max-w-2xl mx-auto">
      <div className="flex items-center gap-3 mb-8">
        <button onClick={() => router.back()} className="p-2 rounded-[8px] text-[#6b7280] hover:bg-black/[0.04]">
          <ArrowLeft className="w-4 h-4" />
        </button>
        <h1 className="text-xl font-bold text-[#0f172a]">Post a Vehicle</h1>
      </div>

      {/* Step indicator */}
      <div className="flex items-center gap-0 mb-8">
        {STEPS.map((s, i) => (
          <div key={s.id} className="flex items-center flex-1">
            <div className="flex flex-col items-center">
              <div className={cn(
                'w-8 h-8 rounded-full flex items-center justify-center text-xs font-semibold transition-all',
                s.id === step ? 'bg-[#1a56db] text-white' :
                s.id < step ? 'bg-[#059669] text-white' : 'bg-[#f0f4ff] text-[#6b7280]'
              )}>
                {s.id < step ? <Check className="w-4 h-4" /> : s.id}
              </div>
              <p className="text-[10px] text-[#9ca3af] mt-1 hidden sm:block">{s.label}</p>
            </div>
            {i < STEPS.length - 1 && (
              <div className={cn('flex-1 h-0.5 mx-1', s.id < step ? 'bg-[#059669]' : 'bg-[#e5e7eb]')} />
            )}
          </div>
        ))}
      </div>

      <form onSubmit={handleSubmit((data) => createMutation.mutate(data))}>
        <div className="glass-card p-6 space-y-4">
          {/* Step 1: Basic Info */}
          {step === 1 && (
            <>
              <h2 className="text-base font-semibold text-[#0f172a] mb-2">Basic Information</h2>
              <div>
                <Label required>Ad Title</Label>
                <Input placeholder="e.g., 2021 Toyota Camry XLE — Excellent Condition" {...register('title')} error={errors.title?.message} className="mt-1.5" />
              </div>
              <div>
                <Label>Description</Label>
                <Textarea placeholder="Describe the vehicle, its history, features, and any extras..." {...register('description')} className="mt-1.5" rows={4} />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <Label required>Category</Label>
                  <Select {...register('categoryId')} className="mt-1.5">
                    <option value="">Select category</option>
                    {categories?.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
                  </Select>
                </div>
                <div>
                  <Label>Body Type</Label>
                  <Select {...register('bodyTypeId')} className="mt-1.5">
                    <option value="">Select body type</option>
                    {bodyTypes?.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
                  </Select>
                </div>
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <Label required>Brand</Label>
                  <Select {...register('brandId')} error={errors.brandId?.message} className="mt-1.5">
                    <option value="">Select brand</option>
                    {brands?.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
                  </Select>
                </div>
                <div>
                  <Label required>Model</Label>
                  <Select {...register('modelId')} error={errors.modelId?.message} disabled={!brandId} className="mt-1.5">
                    <option value="">Select model</option>
                    {models?.map((m) => <option key={m.id} value={m.id}>{m.name}</option>)}
                  </Select>
                </div>
              </div>
              {myStores && myStores.length > 0 && (
                <div>
                  <Label>Post under Store (optional)</Label>
                  <Select {...register('storeId')} className="mt-1.5">
                    <option value="">Post as private seller</option>
                    {myStores.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
                  </Select>
                </div>
              )}
            </>
          )}

          {/* Step 2: Specifications */}
          {step === 2 && (
            <>
              <h2 className="text-base font-semibold text-[#0f172a] mb-2">Vehicle Specifications</h2>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <Label required>Year</Label>
                  <Input type="number" placeholder="2021" {...register('year')} error={errors.year?.message} className="mt-1.5" />
                </div>
                <div>
                  <Label>Mileage (km)</Label>
                  <Input type="number" placeholder="45000" {...register('mileage')} className="mt-1.5" />
                </div>
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <Label>Fuel Type</Label>
                  <Select {...register('fuelType')} className="mt-1.5">
                    <option value="">Select fuel</option>
                    {FUEL_TYPES.map((f) => <option key={f} value={f}>{f}</option>)}
                  </Select>
                </div>
                <div>
                  <Label>Transmission</Label>
                  <Select {...register('transmission')} className="mt-1.5">
                    <option value="">Select transmission</option>
                    {TRANSMISSIONS.map((t) => <option key={t} value={t}>{t}</option>)}
                  </Select>
                </div>
              </div>
              <div>
                <Label required>Condition</Label>
                <Select {...register('condition')} error={errors.condition?.message} className="mt-1.5">
                  {CONDITIONS.map((c) => <option key={c} value={c}>{c.replace('_', ' ')}</option>)}
                </Select>
              </div>
              <div className="flex gap-4 pt-2">
                <label className="flex items-center gap-2 text-sm cursor-pointer">
                  <input type="checkbox" {...register('isPreorderEnabled')} className="w-4 h-4 rounded" />
                  Enable preorders
                </label>
                <label className="flex items-center gap-2 text-sm cursor-pointer">
                  <input type="checkbox" {...register('isBiddingEnabled')} className="w-4 h-4 rounded" />
                  Enable bidding
                </label>
              </div>
            </>
          )}

          {/* Step 3: Location & Price */}
          {step === 3 && (
            <>
              <h2 className="text-base font-semibold text-[#0f172a] mb-2">Location & Pricing</h2>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <Label required>Price</Label>
                  <Input type="number" placeholder="0" {...register('price')} error={errors.price?.message} className="mt-1.5" />
                </div>
                <div>
                  <Label required>Currency</Label>
                  <Select {...register('currency')} className="mt-1.5">
                    {CURRENCIES.map((c) => <option key={c} value={c}>{c}</option>)}
                  </Select>
                </div>
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <Label required>Country</Label>
                  <Select {...register('country')} error={errors.country?.message} className="mt-1.5">
                    <option value="LK">Sri Lanka</option>
                    <option value="MV">Maldives</option>
                    <option value="SG">Singapore</option>
                    <option value="AU">Australia</option>
                    <option value="GB">United Kingdom</option>
                  </Select>
                </div>
                <div>
                  <Label>City</Label>
                  <Input placeholder="Colombo" {...register('city')} className="mt-1.5" />
                </div>
              </div>
              <div>
                <Label>Address</Label>
                <Input placeholder="Street address (optional)" {...register('address')} className="mt-1.5" />
              </div>
            </>
          )}

          {/* Step 4: Review */}
          {step === 4 && (
            <>
              <h2 className="text-base font-semibold text-[#0f172a] mb-2">Review & Submit</h2>
              <div className="p-4 bg-[#f0f4ff] rounded-[10px]">
                <p className="text-sm text-[#1a56db] font-medium mb-1">Almost done!</p>
                <p className="text-sm text-[#374151]">
                  Your ad will be submitted for review. Once approved it will go live. You can add photos after creating the ad.
                </p>
              </div>
              <div className="p-4 bg-[#fef3c7] rounded-[10px]">
                <p className="text-xs font-medium text-[#d97706]">Note</p>
                <p className="text-xs text-[#92400e] mt-0.5">
                  Free accounts get 3 ads per month. Additional ads require payment.
                </p>
              </div>
            </>
          )}
        </div>

        {/* Navigation */}
        <div className="flex items-center justify-between mt-5">
          {step > 1 ? (
            <Button type="button" variant="outline" onClick={() => setStep((s) => s - 1)}>
              <ArrowLeft className="w-4 h-4" />
              Back
            </Button>
          ) : <div />}

          {step < 4 ? (
            <Button type="button" onClick={nextStep}>
              Next
              <ArrowRight className="w-4 h-4" />
            </Button>
          ) : (
            <Button type="submit" loading={createMutation.isPending}>
              <Check className="w-4 h-4" />
              Submit Ad
            </Button>
          )}
        </div>
      </form>
    </div>
  );
}
