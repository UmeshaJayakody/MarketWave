"use client";

import { useQuery } from "@tanstack/react-query";
import Link from "next/link";
import { LogoLoader } from "@/components/layout/logo-loader";
import { SellerGate } from "@/components/seller/seller-gate";
import { Button } from "@/components/ui/button";
import { Card, CardDescription, CardTitle } from "@/components/ui/card";
import { useAuthStore } from "@/lib/auth/store";
import { storesApi } from "@/lib/sites/api";
import { OpenStoreForm } from "./open-store-form";

/** The onboarding step that fits the visitor: sign up, become a seller, or open the store. */
export function JoinAsDealer() {
  const status = useAuthStore((state) => state.status);
  const mine = useQuery({ queryKey: ["stores", "mine"], queryFn: storesApi.mine, enabled: status === "authenticated" });

  if (status === "loading" || (status === "authenticated" && mine.isPending)) return <LogoLoader className="min-h-[50vh]" />;

  if (status === "anonymous") {
    return (
      <Card className="items-start gap-4">
        <CardTitle className="text-xl">Start with a free seller account</CardTitle>
        <CardDescription className="text-base">Then name your store and pick a design.</CardDescription>
        <div className="flex flex-wrap gap-2">
          <Button asChild><Link href="/register?next=/dealers/join">Create an account</Link></Button>
          <Button asChild variant="outline"><Link href="/login?next=%2Fdealers%2Fjoin">I already have one</Link></Button>
        </div>
      </Card>
    );
  }

  const owned = mine.data?.find((store) => store.role === "OWNER");
  if (owned) {
    return (
      <Card className="items-start gap-4">
        <CardTitle className="text-xl">You already have a store: {owned.name}</CardTitle>
        <div className="flex flex-wrap gap-2">
          <Button asChild><Link href={`/editor/${owned.id}`}>Edit your website</Link></Button>
          <Button asChild variant="outline"><Link href="/seller/store">Store settings</Link></Button>
        </div>
      </Card>
    );
  }

  return (
    <SellerGate>
      <OpenStoreForm />
    </SellerGate>
  );
}
