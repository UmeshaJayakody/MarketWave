import { CheckIcon } from "lucide-react";
import { formatMileage, label } from "@/lib/listings/format";
import type { Vehicle } from "@/lib/listings/types";

/** The vehicle's key facts as a definition list, then its ticked features. */
export function SpecList({ vehicle }: { vehicle: Vehicle }) {
  const rows: [string, string | number | null][] = [
    ["Make", vehicle.brand],
    ["Model", vehicle.model],
    ["Year of manufacture", vehicle.manufactureYear],
    ["Registered", vehicle.registrationYear],
    ["Condition", label(vehicle.condition)],
    ["Mileage", formatMileage(vehicle.mileageKm)],
    ["Fuel", label(vehicle.fuelType)],
    ["Transmission", label(vehicle.transmission)],
    ["Engine", vehicle.engineCc ? `${vehicle.engineCc.toLocaleString("en")} cc` : null],
    ["Body type", vehicle.bodyType],
    ["Colour", vehicle.color],
    ["Category", vehicle.category],
  ];

  return (
    <div className="flex flex-col gap-6">
      <dl className="grid grid-cols-1 gap-x-8 sm:grid-cols-2">
        {rows
          .filter(([, value]) => value != null && value !== "")
          .map(([name, value]) => (
            <div key={name} className="flex justify-between gap-4 border-b py-2.5 text-sm">
              <dt className="text-muted-foreground">{name}</dt>
              <dd className="text-right font-medium">{value}</dd>
            </div>
          ))}
      </dl>

      {vehicle.features.length > 0 && (
        <div className="flex flex-col gap-3">
          <h3 className="font-semibold">Features</h3>
          <ul className="grid grid-cols-1 gap-2 text-sm sm:grid-cols-2">
            {vehicle.features.map((feature) => (
              <li key={feature.value} className="flex items-center gap-2">
                <CheckIcon className="size-4 text-success" />
                {feature.label}
              </li>
            ))}
          </ul>
        </div>
      )}
    </div>
  );
}
