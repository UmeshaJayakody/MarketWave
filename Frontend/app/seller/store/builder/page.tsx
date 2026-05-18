'use client';

import { useEffect, useState } from 'react';
import { useQuery, useMutation } from '@tanstack/react-query';
import { toast } from 'sonner';
import { Palette, Layout, Type, Eye, Save } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Label } from '@/components/ui/label';
import { Select } from '@/components/ui/select';
import { Input } from '@/components/ui/input';
import { Skeleton } from '@/components/ui/loading';
import { storeApi } from '@/lib/api/stores';
import { authApi } from '@/lib/api/auth';
import Link from 'next/link';

const THEME_COLORS = [
  { label: 'Blue', value: '#1a56db' },
  { label: 'Emerald', value: '#059669' },
  { label: 'Violet', value: '#7c3aed' },
  { label: 'Rose', value: '#e11d48' },
  { label: 'Amber', value: '#d97706' },
  { label: 'Slate', value: '#475569' },
];

const SECTION_OPTIONS = [
  { value: 'FEATURED', label: 'Featured Listings' },
  { value: 'ALL', label: 'All Listings' },
  { value: 'ABOUT', label: 'About Us' },
  { value: 'CONTACT', label: 'Contact Info' },
  { value: 'TESTIMONIALS', label: 'Testimonials' },
];

export default function StoreBuilderPage() {
  const [config, setConfig] = useState<Record<string, unknown>>({
    primaryColor: '#1a56db',
    heroText: '',
    sections: ['FEATURED', 'ALL', 'CONTACT'],
    layout: 'GRID',
  });

  const { data: me, isLoading: meLoading } = useQuery({
    queryKey: ['me'],
    queryFn: authApi.getMe,
  });

  const storeId = me?.store?.id;

  const { data: pageConfig, isLoading: configLoading } = useQuery({
    queryKey: ['store-page-config', storeId],
    queryFn: () => storeApi.getPageConfig(storeId!),
    enabled: !!storeId,
  });

  useEffect(() => {
    if (pageConfig) {
      setConfig({
        primaryColor: pageConfig.primaryColor ?? '#1a56db',
        heroText: pageConfig.heroText ?? '',
        sections: pageConfig.sections ?? ['FEATURED', 'ALL', 'CONTACT'],
        layout: pageConfig.layout ?? 'GRID',
      });
    }
  }, [pageConfig]);

  const saveMutation = useMutation({
    mutationFn: () => storeApi.updatePageConfig(storeId!, config),
    onSuccess: () => toast.success('Page configuration saved'),
    onError: () => toast.error('Failed to save configuration'),
  });

  const isLoading = meLoading || configLoading;
  const primaryColor = String(config.primaryColor ?? '#1a56db');
  const sections = (config.sections as string[]) ?? [];

  function toggleSection(value: string) {
    setConfig((prev) => {
      const current = (prev.sections as string[]) ?? [];
      const next = current.includes(value)
        ? current.filter((s) => s !== value)
        : [...current, value];
      return { ...prev, sections: next };
    });
  }

  if (isLoading) {
    return (
      <div className="container py-8 max-w-2xl mx-auto space-y-5">
        <Skeleton className="h-8 w-40" />
        <Skeleton className="h-64 rounded-[14px]" />
      </div>
    );
  }

  if (!storeId) {
    return (
      <div className="container py-16 text-center">
        <p className="text-sm text-[#6b7280] mb-4">You need to create a store before using the page builder.</p>
        <Link href="/seller/store"><Button>Set Up Store</Button></Link>
      </div>
    );
  }

  return (
    <div className="container py-8 max-w-2xl mx-auto">
      <div className="flex items-center justify-between mb-6">
        <div className="flex items-center gap-3">
          <div className="w-9 h-9 rounded-xl bg-[#e8f0fe] flex items-center justify-center">
            <Layout className="w-5 h-5 text-[#1a56db]" />
          </div>
          <div>
            <h1 className="text-xl font-bold text-[#0f172a]">Page Builder</h1>
            <p className="text-sm text-[#6b7280]">Customize your public store page</p>
          </div>
        </div>
        <div className="flex gap-2">
          {me?.store?.slug && (
            <Link href={`/stores/${me.store.slug}`} target="_blank">
              <Button variant="outline" size="sm">
                <Eye className="w-3.5 h-3.5" />
                Preview
              </Button>
            </Link>
          )}
          <Button size="sm" loading={saveMutation.isPending} onClick={() => saveMutation.mutate()}>
            <Save className="w-3.5 h-3.5" />
            Save
          </Button>
        </div>
      </div>

      {/* Theme color */}
      <div className="glass-card p-6 mb-5">
        <h2 className="text-sm font-semibold text-[#0f172a] mb-4 flex items-center gap-2">
          <Palette className="w-4 h-4 text-[#1a56db]" />
          Theme Color
        </h2>
        <div className="flex items-center gap-3 flex-wrap">
          {THEME_COLORS.map((c) => (
            <button
              key={c.value}
              onClick={() => setConfig((p) => ({ ...p, primaryColor: c.value }))}
              className="flex flex-col items-center gap-1.5 group"
              title={c.label}
            >
              <div
                className="w-8 h-8 rounded-full transition-transform group-hover:scale-110"
                style={{
                  backgroundColor: c.value,
                  boxShadow: primaryColor === c.value ? `0 0 0 3px white, 0 0 0 5px ${c.value}` : 'none',
                }}
              />
              <span className="text-[10px] text-[#6b7280]">{c.label}</span>
            </button>
          ))}
          <div className="flex items-center gap-2 ml-2">
            <Label className="text-xs whitespace-nowrap">Custom</Label>
            <input
              type="color"
              value={primaryColor}
              onChange={(e) => setConfig((p) => ({ ...p, primaryColor: e.target.value }))}
              className="w-8 h-8 rounded cursor-pointer border border-[#e5e7eb] bg-white"
            />
          </div>
        </div>
      </div>

      {/* Hero text */}
      <div className="glass-card p-6 mb-5">
        <h2 className="text-sm font-semibold text-[#0f172a] mb-4 flex items-center gap-2">
          <Type className="w-4 h-4 text-[#1a56db]" />
          Hero Tagline
        </h2>
        <Input
          placeholder="e.g. Sri Lanka's Premier Luxury Car Dealer"
          value={String(config.heroText ?? '')}
          onChange={(e) => setConfig((p) => ({ ...p, heroText: e.target.value }))}
        />
        <p className="text-xs text-[#9ca3af] mt-1.5">Shown in the hero banner of your store page</p>
      </div>

      {/* Sections */}
      <div className="glass-card p-6 mb-5">
        <h2 className="text-sm font-semibold text-[#0f172a] mb-4 flex items-center gap-2">
          <Layout className="w-4 h-4 text-[#1a56db]" />
          Page Sections
        </h2>
        <p className="text-xs text-[#6b7280] mb-3">Choose which sections appear on your store page</p>
        <div className="space-y-2">
          {SECTION_OPTIONS.map((s) => (
            <label
              key={s.value}
              className="flex items-center gap-3 p-3 rounded-[10px] hover:bg-black/[0.02] cursor-pointer"
            >
              <input
                type="checkbox"
                checked={sections.includes(s.value)}
                onChange={() => toggleSection(s.value)}
                className="w-4 h-4 accent-[#1a56db]"
              />
              <span className="text-sm text-[#0f172a]">{s.label}</span>
            </label>
          ))}
        </div>
      </div>

      {/* Layout */}
      <div className="glass-card p-6 mb-6">
        <h2 className="text-sm font-semibold text-[#0f172a] mb-4 flex items-center gap-2">
          <Layout className="w-4 h-4 text-[#1a56db]" />
          Listing Display
        </h2>
        <div>
          <Label>Layout</Label>
          <Select
            value={String(config.layout ?? 'GRID')}
            onChange={(e) => setConfig((p) => ({ ...p, layout: e.target.value }))}
            className="mt-1.5"
          >
            <option value="GRID">Grid (3 columns)</option>
            <option value="LIST">List (full width rows)</option>
            <option value="MASONRY">Masonry</option>
          </Select>
        </div>
      </div>

      <Button className="w-full" loading={saveMutation.isPending} onClick={() => saveMutation.mutate()}>
        <Save className="w-4 h-4" />
        Save Configuration
      </Button>
    </div>
  );
}
