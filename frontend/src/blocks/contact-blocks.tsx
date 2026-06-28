import { MailIcon, MapPinIcon, MessageCircleIcon, PhoneIcon } from "lucide-react";
import { whatsappNumber } from "@/lib/listings/format";
import type { OpeningHours, PublicStore } from "@/lib/sites/types";
import { Section } from "./section";
import { bool, str, type BlockRenderProps } from "./types";

const DAY_NAMES: Record<OpeningHours["day"], string> = {
  MON: "Monday", TUE: "Tuesday", WED: "Wednesday", THU: "Thursday", FRI: "Friday", SAT: "Saturday", SUN: "Sunday",
};

/** OpenStreetMap's embeddable map around the store; no API key and no cookies. */
function mapUrl(store: PublicStore): string | null {
  if (store.latitude == null || store.longitude == null) return null;
  const d = 0.01;
  const bbox = [store.longitude - d, store.latitude - d, store.longitude + d, store.latitude + d].join(",");
  return `https://www.openstreetmap.org/export/embed.html?bbox=${bbox}&layer=mapnik&marker=${store.latitude},${store.longitude}`;
}

export function ContactBlock({ block, context }: BlockRenderProps) {
  const { store } = context;
  const map = bool(block.props, "showMap", true) ? mapUrl(store) : null;
  const address = [store.address, store.city].filter(Boolean).join(", ");
  const rows = [
    store.phone && { icon: PhoneIcon, label: store.phone, href: `tel:${store.phone.replace(/[^\d+]/g, "")}` },
    bool(block.props, "showWhatsApp", true) && store.whatsapp && {
      icon: MessageCircleIcon, label: `WhatsApp ${store.whatsapp}`, href: `https://wa.me/${whatsappNumber(store.whatsapp, store.country)}`,
    },
    store.email && { icon: MailIcon, label: store.email, href: `mailto:${store.email}` },
    address && {
      icon: MapPinIcon, label: address,
      href: `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(`${store.name}, ${address}`)}`,
    },
  ].filter(Boolean) as { icon: typeof PhoneIcon; label: string; href: string }[];

  return (
    <Section heading={str(block.props, "heading")} subheading={str(block.props, "text")}>
      <div className={map ? "grid gap-6 @3xl:grid-cols-2" : ""}>
        <ul className="flex flex-col gap-3">
          {rows.map(({ icon: Icon, label, href }) => (
            <li key={label}>
              <a href={href} target={href.startsWith("http") ? "_blank" : undefined} rel="noopener noreferrer"
                className="flex items-center gap-3 rounded-lg border bg-card p-4 transition hover:border-primary/50">
                <Icon className="size-5 shrink-0 text-primary" />
                <span className="font-medium">{label}</span>
              </a>
            </li>
          ))}
          {rows.length === 0 && <li className="text-muted-foreground">Add your phone and address in the store profile.</li>}
        </ul>
        {map && (
          <iframe
            title={`Map showing ${store.name}`}
            src={map}
            loading="lazy"
            className="h-72 w-full rounded-lg border"
            referrerPolicy="no-referrer"
          />
        )}
      </div>
    </Section>
  );
}

export function HoursBlock({ block, context }: BlockRenderProps) {
  const hours = context.store.openingHours;
  return (
    <Section heading={str(block.props, "heading")} narrow>
      {hours.length === 0 ? (
        <p className="text-muted-foreground">Add your opening hours in the store profile.</p>
      ) : (
        <dl className="divide-y rounded-xl border bg-card">
          {(Object.keys(DAY_NAMES) as OpeningHours["day"][]).map((day) => {
            const entry = hours.find((h) => h.day === day);
            return (
              <div key={day} className="flex justify-between px-5 py-3">
                <dt>{DAY_NAMES[day]}</dt>
                <dd className={entry ? "font-medium" : "text-muted-foreground"}>{entry ? `${entry.open} – ${entry.close}` : "Closed"}</dd>
              </div>
            );
          })}
        </dl>
      )}
      {str(block.props, "note") && <p className="text-sm text-muted-foreground">{str(block.props, "note")}</p>}
    </Section>
  );
}
