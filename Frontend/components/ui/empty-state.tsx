'use client';

import * as React from 'react';
import { InboxIcon } from 'lucide-react';
import { cn } from '@/lib/utils/cn';

interface EmptyStateProps {
  title: string;
  description?: string;
  action?: React.ReactNode;
  icon?: React.ReactNode;
  className?: string;
}

export function EmptyState({ title, description, action, icon, className }: EmptyStateProps) {
  return (
    <div className={cn('flex flex-col items-center justify-center min-h-[320px] text-center px-4 py-12', className)}>
      <div className="w-14 h-14 rounded-2xl bg-[#f0f4ff] flex items-center justify-center mb-4">
        {icon ?? <InboxIcon className="w-7 h-7 text-[#1a56db]/60" />}
      </div>
      <h3 className="text-base font-semibold text-[#0f172a] mb-1.5">{title}</h3>
      {description && (
        <p className="text-sm text-[#6b7280] mb-5 max-w-sm leading-relaxed">{description}</p>
      )}
      {action}
    </div>
  );
}
