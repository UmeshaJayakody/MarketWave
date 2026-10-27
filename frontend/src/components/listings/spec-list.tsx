import { formatMileage, label } from "@/lib/listings/format";
import type { Availability, Vehicle } from "@/lib/listings/types";
import { arrivalLabel, originName } from "@/lib/preorders/format";

/** The vehicle's key facts as a ruled grid of label and value, then its features. A pre-order says when and where from first. */
export function SpecList({ vehicle, availability }: { vehicle: Vehicle; availability?: Availability }) {
  const preOrder = availability?.type === "PRE_ORDER";
  const rows: [string, string | number | null][] = [
    ...(preOrder ? [["Arrives", arrivalLabel(availability.expectedArrival)], ["From", originName(availability.originCountry)]] as [string, string | null][] : []),
    ["Make", vehicle.brand],
    ["Model", vehicle.model],
    ["Year", vehicle.manufactureYear],
    ["Registered", vehicle.registrationYear],
    ["Condition", label(vehicle.condition)],
    ["Mileage", formatMileage(vehicle.mileageKm)],
    ["Fuel", label(vehicle.fuelType)],
    ["Gearbox", label(vehicle.transmission)],
    ["Engine", vehicle.engineCc ? `${vehicle.engineCc.toLocaleString("en")} cc` : null],
    ["Body", vehicle.bodyType],
    ["Colour", vehicle.color],
    ["Category", vehicle.category],
  ];

  return (
    <div className="flex flex-col gap-7">
      <dl className="grid grid-cols-2 border-t tabular-nums sm:grid-cols-4">
        {rows
          .filter(([, value]) => value != null && value !== "")
          .map(([name, value]) => (
            <div key={name} className="flex flex-col gap-0.5 border-b py-3.5 pr-3">
              <dt className="caps text-muted-foreground">{name}</dt>
              <dd className="font-semibold">{value}</dd>
            </div>
          ))}
      </dl>

      {vehicle.features.length > 0 && (
        <div className="flex flex-col gap-3">
          <h3 className="text-lg font-bold tracking-tight">Features</h3>
          <ul className="grid grid-cols-1 gap-2.5 text-sm sm:grid-cols-2 lg:grid-cols-3">
            {vehicle.features.map((feature) => (
              <li key={feature.value} className="flex items-baseline gap-3">
                <span aria-hidden className="size-2 shrink-0 translate-y-[-1px] bg-brand" />
                {feature.label}
              </li>
            ))}
          </ul>
        </div>
      )}
    </div>
  );
}
