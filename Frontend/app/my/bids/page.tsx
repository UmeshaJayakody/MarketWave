'use client';

import { Gavel } from 'lucide-react';
import { EmptyState } from '@/components/ui/empty-state';
import Link from 'next/link';
import { Button } from '@/components/ui/button';

export default function MyBidsPage() {
  return (
    <div className="container py-8">
      <div className="max-w-2xl mx-auto">
        <div className="mb-6">
          <h1 className="text-xl font-bold text-[#0f172a]">My Bids</h1>
          <p className="text-sm text-[#6b7280] mt-0.5">Track your auction bids and bidding history</p>
        </div>

        <EmptyState
          icon={<Gavel className="w-7 h-7 text-[#1a56db]/60" />}
          title="No bids yet"
          description="You have not placed any bids yet. Find vehicles with active auctions and place your first bid."
          action={
            <Link href="/vehicles">
              <Button>Browse Vehicles</Button>
            </Link>
          }
        />
      </div>
    </div>
  );
}
