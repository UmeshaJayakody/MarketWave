'use client';

import { useQuery } from '@tanstack/react-query';
import { CreditCard, CheckCircle2, XCircle, Clock } from 'lucide-react';
import { EmptyState } from '@/components/ui/empty-state';
import { Skeleton } from '@/components/ui/loading';
import { StatusBadge } from '@/components/ui/badge';
import { paymentApi } from '@/lib/api/payments';
import { formatCurrency } from '@/lib/utils/format';
import { formatDistanceToNow } from 'date-fns';
import type { Payment } from '@/lib/types';

const purposeLabel: Record<string, string> = {
  EXTRA_AD_SLOT: 'Extra Ad Slot',
  STORE_SUBSCRIPTION: 'Store Subscription',
  AD_BOOST: 'Ad Boost',
  PREORDER_DEPOSIT: 'Preorder Deposit',
};

const statusIcon = {
  COMPLETED: <CheckCircle2 className="w-4 h-4 text-green-500" />,
  FAILED: <XCircle className="w-4 h-4 text-red-500" />,
  PENDING: <Clock className="w-4 h-4 text-yellow-500" />,
  REFUNDED: <CheckCircle2 className="w-4 h-4 text-blue-500" />,
};

function PaymentRow({ payment }: { payment: Payment }) {
  return (
    <div className="glass-card p-4 flex items-center gap-4">
      <div className="flex-shrink-0 w-10 h-10 rounded-full bg-[#f0f4ff] flex items-center justify-center">
        {statusIcon[payment.status] ?? <CreditCard className="w-4 h-4 text-[#1a56db]" />}
      </div>
      <div className="flex-1 min-w-0">
        <p className="text-sm font-medium text-[#0f172a]">
          {purposeLabel[payment.purpose] ?? payment.purpose}
        </p>
        <p className="text-xs text-[#9ca3af]">
          {formatDistanceToNow(new Date(payment.createdAt), { addSuffix: true })}
          {payment.gatewayPaymentId && (
            <span className="ml-2 font-mono">#{payment.gatewayPaymentId.slice(-8)}</span>
          )}
        </p>
      </div>
      <div className="text-right shrink-0">
        <p className="text-sm font-semibold text-[#0f172a]">
          {formatCurrency(payment.amount, payment.currency)}
        </p>
        <StatusBadge status={payment.status} />
      </div>
    </div>
  );
}

export default function SellerPaymentsPage() {
  const { data, isLoading } = useQuery({
    queryKey: ['my-payments'],
    queryFn: () => paymentApi.getMyPayments(),
  });

  const payments = data ?? [];

  return (
    <div className="container py-8">
      <div className="max-w-2xl mx-auto">
        <div className="mb-6">
          <h1 className="text-xl font-bold text-[#0f172a]">Payment History</h1>
          <p className="text-sm text-[#6b7280] mt-0.5">Your billing and transaction records</p>
        </div>

        {isLoading ? (
          <div className="space-y-3">
            {Array.from({ length: 5 }).map((_, i) => (
              <div key={i} className="glass-card p-4 flex items-center gap-4">
                <Skeleton className="w-10 h-10 rounded-full shrink-0" />
                <div className="flex-1 space-y-2">
                  <Skeleton className="h-4 w-1/2" />
                  <Skeleton className="h-3 w-1/3" />
                </div>
                <div className="shrink-0 space-y-1 text-right">
                  <Skeleton className="h-4 w-20" />
                  <Skeleton className="h-5 w-16" />
                </div>
              </div>
            ))}
          </div>
        ) : payments.length === 0 ? (
          <EmptyState
            icon={<CreditCard className="w-7 h-7 text-[#1a56db]/60" />}
            title="No payments yet"
            description="Your subscription and ad boost payments will appear here."
          />
        ) : (
          <div className="space-y-3">
            {payments.map((p) => (
              <PaymentRow key={p.id} payment={p} />
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
