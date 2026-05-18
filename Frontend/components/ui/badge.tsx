import * as React from 'react';
import { cn } from '@/lib/utils/cn';

type BadgeVariant = 'default' | 'primary' | 'success' | 'warning' | 'danger' | 'info' | 'outline';

interface BadgeProps extends React.HTMLAttributes<HTMLSpanElement> {
  variant?: BadgeVariant;
  size?: 'sm' | 'md';
}

const variants: Record<BadgeVariant, string> = {
  default: 'bg-[#f3f4f6] text-[#374151]',
  primary: 'bg-[#e8f0fe] text-[#1a56db]',
  success: 'bg-[#d1fae5] text-[#059669]',
  warning: 'bg-[#fef3c7] text-[#d97706]',
  danger: 'bg-[#fee2e2] text-[#dc2626]',
  info: 'bg-[#e0f2fe] text-[#0891b2]',
  outline: 'border border-black/10 text-[#374151] bg-transparent',
};

export function Badge({ className, variant = 'default', size = 'md', ...props }: BadgeProps) {
  return (
    <span
      className={cn(
        'inline-flex items-center font-medium rounded-full',
        size === 'sm' ? 'text-xs px-2 py-0.5' : 'text-xs px-2.5 py-1',
        variants[variant],
        className
      )}
      {...props}
    />
  );
}

export function StatusBadge({ status }: { status: string }) {
  const map: Record<string, BadgeVariant> = {
    ACTIVE: 'success',
    APPROVED: 'success',
    OPEN: 'success',
    RUNNING: 'success',
    PENDING: 'warning',
    CONTACTED: 'warning',
    SCHEDULED: 'info',
    SOLD: 'default',
    CLOSED: 'default',
    CANCELLED: 'default',
    REJECTED: 'danger',
    SUSPENDED: 'danger',
    BLOCKED: 'danger',
    DRAFT: 'outline',
    NEW: 'primary',
    ACCEPTED: 'success',
  };

  const labels: Record<string, string> = {
    ACTIVE: 'Active',
    APPROVED: 'Approved',
    OPEN: 'Open',
    RUNNING: 'Running',
    PENDING: 'Pending',
    CONTACTED: 'Contacted',
    SCHEDULED: 'Scheduled',
    SOLD: 'Sold',
    CLOSED: 'Closed',
    CANCELLED: 'Cancelled',
    REJECTED: 'Rejected',
    SUSPENDED: 'Suspended',
    BLOCKED: 'Blocked',
    DRAFT: 'Draft',
    NEW: 'New',
    ACCEPTED: 'Accepted',
  };

  return (
    <Badge variant={map[status] ?? 'default'}>
      {labels[status] ?? status}
    </Badge>
  );
}
