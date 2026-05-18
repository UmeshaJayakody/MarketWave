'use client';

import { useEffect, useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { toast } from 'sonner';
import { Store, Upload, Globe, Phone, MapPin, FileText, Image, Plus } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Textarea } from '@/components/ui/textarea';
import { Select } from '@/components/ui/select';
import { Skeleton } from '@/components/ui/loading';
import { storeApi } from '@/lib/api/stores';
import { authApi } from '@/lib/api/auth';
import Link from 'next/link';

const schema = z.object({
  name: z.string().min(2, 'Store name is required'),
  description: z.string().optional(),
  website: z.string().url('Invalid URL').optional().or(z.literal('')),
  phone: z.string().optional(),
  country: z.string().optional(),
  city: z.string().optional(),
  address: z.string().optional(),
});
type FormData = z.infer<typeof schema>;

export default function StoreSettingsPage() {
  const qc = useQueryClient();
  const [uploading, setUploading] = useState(false);

  const { data: me, isLoading: meLoading } = useQuery({
    queryKey: ['me'],
    queryFn: authApi.getMe,
  });

  const storeId = me?.store?.id;

  const { data: store, isLoading: storeLoading } = useQuery({
    queryKey: ['my-store', storeId],
    queryFn: () => storeApi.getById(storeId!),
    enabled: !!storeId,
  });

  const { register, handleSubmit, reset, formState: { errors, isSubmitting } } = useForm<FormData>({
    resolver: zodResolver(schema),
  });

  useEffect(() => {
    if (store) {
      reset({
        name: store.name,
        description: store.description ?? '',
        website: store.website ?? '',
        phone: store.phone ?? '',
        country: store.country ?? '',
        city: store.city ?? '',
        address: store.address ?? '',
      });
    }
  }, [store, reset]);

  const updateMutation = useMutation({
    mutationFn: (data: FormData) => storeApi.update(storeId!, data),
    onSuccess: () => {
      toast.success('Store settings saved');
      qc.invalidateQueries({ queryKey: ['my-store', storeId] });
    },
    onError: () => toast.error('Failed to save changes'),
  });

  const createMutation = useMutation({
    mutationFn: (data: FormData) => storeApi.create(data),
    onSuccess: () => {
      toast.success('Store created!');
      qc.invalidateQueries({ queryKey: ['me'] });
    },
    onError: () => toast.error('Failed to create store'),
  });

  async function handleLogoUpload(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    if (!file || !storeId) return;
    setUploading(true);
    try {
      await (storeApi as any).addMedia(storeId, file, 'LOGO');
      toast.success('Logo updated');
      qc.invalidateQueries({ queryKey: ['my-store', storeId] });
    } catch {
      toast.error('Failed to upload logo');
    } finally {
      setUploading(false);
    }
  }

  async function handleBannerUpload(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    if (!file || !storeId) return;
    setUploading(true);
    try {
      await (storeApi as any).addMedia(storeId, file, 'BANNER');
      toast.success('Banner updated');
      qc.invalidateQueries({ queryKey: ['my-store', storeId] });
    } catch {
      toast.error('Failed to upload banner');
    } finally {
      setUploading(false);
    }
  }

  function onSubmit(data: FormData) {
    if (storeId) {
      updateMutation.mutate(data);
    } else {
      createMutation.mutate(data);
    }
  }

  const isLoading = meLoading || (!!storeId && storeLoading);
  const isSaving = isSubmitting || updateMutation.isPending || createMutation.isPending;

  if (isLoading) {
    return (
      <div className="container py-8 max-w-2xl mx-auto space-y-5">
        <Skeleton className="h-8 w-40" />
        <Skeleton className="h-64 rounded-[14px]" />
        <Skeleton className="h-48 rounded-[14px]" />
      </div>
    );
  }

  return (
    <div className="container py-8 max-w-2xl mx-auto">
      <div className="flex items-center justify-between mb-6">
        <div className="flex items-center gap-3">
          <div className="w-9 h-9 rounded-xl bg-[#e8f0fe] flex items-center justify-center">
            <Store className="w-5 h-5 text-[#1a56db]" />
          </div>
          <div>
            <h1 className="text-xl font-bold text-[#0f172a]">Store Settings</h1>
            <p className="text-sm text-[#6b7280]">{storeId ? 'Manage your store profile' : 'Create your dealer store'}</p>
          </div>
        </div>
        {store?.slug && (
          <Link href={`/stores/${store.slug}`} target="_blank">
            <Button variant="outline" size="sm">
              <Globe className="w-3.5 h-3.5" />
              View Store
            </Button>
          </Link>
        )}
      </div>

      {/* Media section (only shown for existing stores) */}
      {storeId && (
        <div className="glass-card p-6 mb-5">
          <h2 className="text-sm font-semibold text-[#0f172a] mb-4 flex items-center gap-2">
            <Image className="w-4 h-4 text-[#1a56db]" />
            Store Images
          </h2>
          <div className="grid grid-cols-2 gap-4">
            {/* Logo */}
            <div>
              <p className="text-xs text-[#6b7280] mb-2 font-medium">Logo</p>
              <label className="block cursor-pointer">
                <div className="w-full h-24 rounded-[10px] border-2 border-dashed border-[#e5e7eb] hover:border-[#1a56db] transition-colors flex flex-col items-center justify-center gap-2 overflow-hidden bg-[#f9fafb]">
                  {store?.media?.find((m) => m.mediaType === 'LOGO')?.url ? (
                    <img
                      src={store.media.find((m) => m.mediaType === 'LOGO')!.url}
                      alt="Logo"
                      className="w-full h-full object-contain"
                    />
                  ) : (
                    <>
                      <Upload className="w-4 h-4 text-[#9ca3af]" />
                      <span className="text-xs text-[#9ca3af]">Upload logo</span>
                    </>
                  )}
                </div>
                <input type="file" accept="image/*" className="hidden" onChange={handleLogoUpload} disabled={uploading} />
              </label>
            </div>
            {/* Banner */}
            <div>
              <p className="text-xs text-[#6b7280] mb-2 font-medium">Banner</p>
              <label className="block cursor-pointer">
                <div className="w-full h-24 rounded-[10px] border-2 border-dashed border-[#e5e7eb] hover:border-[#1a56db] transition-colors flex flex-col items-center justify-center gap-2 overflow-hidden bg-[#f9fafb]">
                  {store?.media?.find((m) => m.mediaType === 'BANNER')?.url ? (
                    <img
                      src={store.media.find((m) => m.mediaType === 'BANNER')!.url}
                      alt="Banner"
                      className="w-full h-full object-cover"
                    />
                  ) : (
                    <>
                      <Upload className="w-4 h-4 text-[#9ca3af]" />
                      <span className="text-xs text-[#9ca3af]">Upload banner</span>
                    </>
                  )}
                </div>
                <input type="file" accept="image/*" className="hidden" onChange={handleBannerUpload} disabled={uploading} />
              </label>
            </div>
          </div>
        </div>
      )}

      {/* Main form */}
      <div className="glass-card p-6 mb-5">
        <h2 className="text-sm font-semibold text-[#0f172a] mb-4 flex items-center gap-2">
          <FileText className="w-4 h-4 text-[#1a56db]" />
          Store Information
        </h2>
        <form id="store-form" onSubmit={handleSubmit(onSubmit)} className="space-y-4">
          <div>
            <Label required>Store Name</Label>
            <Input placeholder="e.g. Prestige Auto Gallery" {...register('name')} error={errors.name?.message} className="mt-1.5" />
          </div>
          <div>
            <Label>Description</Label>
            <Textarea
              placeholder="Tell buyers about your dealership, specialties, and services..."
              {...register('description')}
              rows={4}
              className="mt-1.5"
            />
          </div>
          <div>
            <Label>Website</Label>
            <Input
              type="url"
              placeholder="https://yourwebsite.com"
              {...register('website')}
              error={errors.website?.message}
              icon={<Globe className="w-4 h-4" />}
              className="mt-1.5"
            />
          </div>
        </form>
      </div>

      <div className="glass-card p-6 mb-5">
        <h2 className="text-sm font-semibold text-[#0f172a] mb-4 flex items-center gap-2">
          <MapPin className="w-4 h-4 text-[#1a56db]" />
          Contact & Location
        </h2>
        <div className="space-y-4">
          <div>
            <Label>Phone</Label>
            <Input
              placeholder="+94 11 234 5678"
              {...register('phone')}
              icon={<Phone className="w-4 h-4" />}
              className="mt-1.5"
            />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <Label>Country</Label>
              <Select {...register('country')} className="mt-1.5">
                <option value="">Select</option>
                <option value="LK">Sri Lanka</option>
                <option value="SG">Singapore</option>
                <option value="MV">Maldives</option>
                <option value="AU">Australia</option>
              </Select>
            </div>
            <div>
              <Label>City</Label>
              <Input placeholder="Colombo" {...register('city')} className="mt-1.5" />
            </div>
          </div>
          <div>
            <Label>Address</Label>
            <Input placeholder="Street address" {...register('address')} className="mt-1.5" />
          </div>
        </div>
      </div>

      <div className="flex items-center justify-between">
        {storeId && (
          <Link href="/seller/store/builder">
            <Button variant="outline">
              <Plus className="w-4 h-4" />
              Page Builder
            </Button>
          </Link>
        )}
        <Button form="store-form" type="submit" loading={isSaving} className={storeId ? '' : 'w-full'}>
          {storeId ? 'Save Changes' : 'Create Store'}
        </Button>
      </div>
    </div>
  );
}
