import * as React from 'react';
import { cn } from '@/lib/utils/cn';
import { TrendingUp, TrendingDown } from 'lucide-react';

interface StatCardProps {
  title: string;
  value: string | number;
  icon?: React.ReactNode;
  change?: number;
  changeLabel?: string;
  className?: string;
  variant?: 'default' | 'primary' | 'success' | 'warning' | 'danger';
}

const variants: Record<string, string> = {
  default: 'from-white/90 to-white/60',
  primary: 'from-[#1a56db]/10 to-[#e8f0fe]/60',
  success: 'from-[#059669]/10 to-[#d1fae5]/60',
  warning: 'from-[#d97706]/10 to-[#fef3c7]/60',
  danger: 'from-[#dc2626]/10 to-[#fee2e2]/60',
};

export function StatCard({ title, value, icon, change, changeLabel, className, variant = 'default' }: StatCardProps) {
  const isPositive = change !== undefined && change >= 0;

  return (
    <div
      className={cn(
        'glass-card p-5 bg-gradient-to-br',
        variants[variant],
        className
      )}
    >
      <div className="flex items-start justify-between">
        <div className="flex-1 min-w-0">
          <p className="text-xs font-medium text-[#6b7280] uppercase tracking-wide truncate">{title}</p>
          <p className="text-2xl font-bold text-[#0f172a] mt-1.5 tabular-nums">{value}</p>
        </div>
        {icon && (
          <div className="w-10 h-10 rounded-xl bg-white/70 flex items-center justify-center text-[#1a56db] shrink-0 ml-3">
            {icon}
          </div>
        )}
      </div>
      {change !== undefined && (
        <div className="flex items-center gap-1 mt-3">
          {isPositive ? (
            <TrendingUp className="w-3.5 h-3.5 text-[#059669]" />
          ) : (
            <TrendingDown className="w-3.5 h-3.5 text-[#dc2626]" />
          )}
          <span className={cn('text-xs font-medium', isPositive ? 'text-[#059669]' : 'text-[#dc2626]')}>
            {isPositive ? '+' : ''}{change}%
          </span>
          {changeLabel && <span className="text-xs text-[#9ca3af]">{changeLabel}</span>}
        </div>
      )}
    </div>
  );
}
