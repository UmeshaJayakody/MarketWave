"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { CarFrontIcon, CircleAlertIcon, TagIcon, Trash2Icon } from "lucide-react";
import Link from "next/link";
import { toast } from "sonner";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Price } from "@/components/ui/price";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage } from "@/lib/api/problem";
import { garageApi, garageKeys } from "@/lib/garage/api";
import type { GarageVehicle } from "@/lib/garage/types";
import { formatMileage, label, listedFor } from "@/lib/listings/format";
import { AddVehicleDialog } from "./add-vehicle-dialog";

const CONFIDENCE: Record<string, string> = { HIGH: "Close match", MEDIUM: "Fair match", LOW: "Rough guide" };

function Estimate({ vehicle }: { vehicle: GarageVehicle }) {
  if (vehicle.estimateStatus === "UNAVAILABLE") {
    return (
      <p className="flex items-center gap-1.5 text-sm text-muted-foreground">
        <CircleAlertIcon className="size-4" /> Estimates are unavailable right now. Try again in a minute.
      </p>
    );
  }
  if (!vehicle.estimate) {
    return <p className="text-sm text-muted-foreground">Not enough similar vehicles are listed to estimate this one yet.</p>;
  }
  const { estimate } = vehicle;
  return (
    <div className="flex flex-col gap-1">
      <p className="text-sm text-muted-foreground">Worth about</p>
      <Price amount={estimate.value} currency={estimate.currency} size="lg" />
      <p className="text-sm text-muted-foreground">{listedFor(estimate.low, estimate.high, estimate.currency)}</p>
      <p className="flex flex-wrap items-center gap-2 text-xs text-muted-foreground">
        <Badge variant={estimate.confidence === "HIGH" ? "success" : "secondary"}>{CONFIDENCE[estimate.confidence]}</Badge>
        Based on {estimate.basis}
      </p>
    </div>
  );
}

/** The vehicles someone owns, each with what it would sell for today. */
export function MyGarage() {
  const queryClient = useQueryClient();
  const garage = useQuery({ queryKey: garageKeys.all, queryFn: garageApi.list });

  const remove = async (vehicle: GarageVehicle) => {
    try {
      await garageApi.remove(vehicle.id);
      void queryClient.invalidateQueries({ queryKey: garageKeys.all });
      toast.success("Removed from My Garage");
    } catch (error) {
      toast.error(errorMessage(error));
    }
  };

  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h2 className="text-[1.75rem] leading-tight font-bold tracking-[-0.035em]">My Garage</h2>
          <p className="text-muted-foreground">What your vehicles would sell for, from similar ones listed now.</p>
        </div>
        <AddVehicleDialog />
      </div>
      {garage.isError ? (
        <Alert variant="error">{errorMessage(garage.error)}</Alert>
      ) : !garage.data ? (
        <Skeleton className="h-48" />
      ) : garage.data.length === 0 ? (
        <Card className="items-center gap-2 py-10 text-center">
          <CarFrontIcon className="size-8 text-muted-foreground" />
          <p className="font-semibold">Nothing in your garage yet</p>
          <p className="text-sm text-muted-foreground">Add your car to see what it&apos;s worth, and watch it change.</p>
        </Card>
      ) : (
        <ul aria-label="My vehicles" className="grid gap-4 md:grid-cols-2">
          {garage.data.map((vehicle) => (
            <li key={vehicle.id}>
              <Card className="h-full gap-4">
                <div className="flex items-start justify-between gap-2">
                  <div className="min-w-0">
                    <p className="font-semibold">{vehicle.nickname ?? `${vehicle.brand} ${vehicle.model}`}</p>
                    <p className="text-sm text-muted-foreground">
                      {[`${vehicle.year} ${vehicle.brand} ${vehicle.model}`, formatMileage(vehicle.mileageKm), label(vehicle.fuelType)]
                        .filter(Boolean).join(" · ")}
                    </p>
                  </div>
                  <ConfirmDialog
                    trigger={<Button variant="ghost" size="icon" aria-label={`Remove ${vehicle.brand} ${vehicle.model}`}><Trash2Icon /></Button>}
                    title="Remove this vehicle?" description="It leaves My Garage. Nothing else changes." confirmLabel="Remove" destructive
                    onConfirm={() => remove(vehicle)} />
                </div>
                <Estimate vehicle={vehicle} />
                <Button asChild variant="outline" size="sm" className="mt-auto self-start">
                  <Link href="/sell"><TagIcon /> Sell it</Link>
                </Button>
              </Card>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
