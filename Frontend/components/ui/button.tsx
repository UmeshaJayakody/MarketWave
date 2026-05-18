import * as React from 'react';
import { cn } from '@/lib/utils/cn';

export interface ButtonProps extends React.ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: 'primary' | 'secondary' | 'outline' | 'ghost' | 'destructive' | 'link';
  size?: 'sm' | 'md' | 'lg' | 'icon';
  loading?: boolean;
}

const Button = React.forwardRef<HTMLButtonElement, ButtonProps>(
  ({ className, variant = 'primary', size = 'md', loading, disabled, children, ...props }, ref) => {
    const base =
      'inline-flex items-center justify-center font-medium rounded-[10px] transition-all duration-150 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-offset-2 disabled:pointer-events-none disabled:opacity-50 select-none';

    const variants: Record<string, string> = {
      primary:
        'bg-[#1a56db] text-white hover:bg-[#1648c0] active:bg-[#1340a8] shadow-sm shadow-blue-200 focus-visible:ring-[#1a56db]',
      secondary:
        'bg-white/80 backdrop-blur-sm text-[#1a56db] border border-[#1a56db]/20 hover:bg-[#e8f0fe] focus-visible:ring-[#1a56db]',
      outline:
        'bg-white/70 backdrop-blur-sm text-[#374151] border border-black/10 hover:bg-white/90 hover:border-black/20 focus-visible:ring-[#1a56db]',
      ghost:
        'text-[#374151] hover:bg-white/70 hover:backdrop-blur-sm focus-visible:ring-[#1a56db]',
      destructive:
        'bg-red-600 text-white hover:bg-red-700 active:bg-red-800 shadow-sm shadow-red-200 focus-visible:ring-red-600',
      link:
        'text-[#1a56db] underline-offset-4 hover:underline p-0 h-auto focus-visible:ring-[#1a56db]',
    };

    const sizes: Record<string, string> = {
      sm: 'h-8 px-3 text-sm gap-1.5',
      md: 'h-10 px-4 text-sm gap-2',
      lg: 'h-11 px-6 text-base gap-2',
      icon: 'h-10 w-10',
    };

    return (
      <button
        ref={ref}
        disabled={disabled || loading}
        className={cn(base, variants[variant], sizes[size], className)}
        {...props}
      >
        {loading && (
          <svg className="animate-spin -ml-0.5 h-4 w-4" fill="none" viewBox="0 0 24 24">
            <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4" />
            <path className="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z" />
          </svg>
        )}
        {children}
      </button>
    );
  }
);

Button.displayName = 'Button';
export { Button };
