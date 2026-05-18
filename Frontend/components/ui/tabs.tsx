'use client';

import * as React from 'react';
import { cn } from '@/lib/utils/cn';

interface Tab {
  id: string;
  label: string;
  icon?: React.ReactNode;
  count?: number;
}

interface TabsProps {
  tabs: Tab[];
  activeTab: string;
  onChange: (id: string) => void;
  className?: string;
}

export function Tabs({ tabs, activeTab, onChange, className }: TabsProps) {
  return (
    <div className={cn('flex gap-1 p-1 bg-white/60 backdrop-blur-sm rounded-[10px] border border-black/[0.07]', className)}>
      {tabs.map((tab) => (
        <button
          key={tab.id}
          onClick={() => onChange(tab.id)}
          className={cn(
            'flex items-center gap-1.5 px-3 py-1.5 text-sm font-medium rounded-[8px] transition-all duration-150',
            activeTab === tab.id
              ? 'bg-white text-[#1a56db] shadow-sm'
              : 'text-[#6b7280] hover:text-[#374151] hover:bg-white/50'
          )}
        >
          {tab.icon}
          {tab.label}
          {tab.count !== undefined && (
            <span className={cn(
              'text-xs px-1.5 py-0.5 rounded-full font-medium',
              activeTab === tab.id
                ? 'bg-[#e8f0fe] text-[#1a56db]'
                : 'bg-black/[0.06] text-[#6b7280]'
            )}>
              {tab.count}
            </span>
          )}
        </button>
      ))}
    </div>
  );
}
