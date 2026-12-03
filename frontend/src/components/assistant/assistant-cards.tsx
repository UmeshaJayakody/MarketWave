import { BookOpenIcon, BusIcon, CarFrontIcon, ChevronRightIcon, GitCompareArrowsIcon, KeyRoundIcon, MapPinIcon, StoreIcon, UserRoundIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import type { ReactNode } from "react";
import type { AssistantCard, CardLink } from "@/lib/assistant/types";
import { formatMileage, formatPrice } from "@/lib/listings/format";
import { siteUrl } from "@/lib/tenancy";

const ROOT_DOMAIN = process.env.NEXT_PUBLIC_ROOT_DOMAIN ?? "localhost:3000";
const PROTOCOL = ROOT_DOMAIN.startsWith("localhost") ? "http" : "https";
const DRIVER: Record<string, string> = { SELF_DRIVE: "Drive yourself", WITH_DRIVER: "With a driver", EITHER: "With or without a driver" };

/** What the assistant's tools found, drawn from the real data under its answer. */
export function AssistantCards({ card }: { card: AssistantCard }) {
  switch (card.kind) {
    case "vehicles":
      return (
        <Frame title={card.title ?? "Vehicles for sale"} more={card.moreHref ? { href: card.moreHref, label: "See them all" } : undefined}>
          {card.items.map((v) => (
            <Row key={v.slug} href={`/ads/${v.slug}`} image={v.imageUrl} icon={<CarFrontIcon />} title={v.title}
              line={[v.price != null && v.currency ? formatPrice(v.price, v.currency) : null].filter(Boolean).join("")}
              detail={[v.year, formatMileage(v.mileageKm), v.city, v.dealer ? "Dealer" : null].filter(Boolean).join(" · ")} />
          ))}
        </Frame>
      );
    case "comparison":
      return (
        <Link href={card.href} className="flex items-start gap-3 border bg-card p-3 transition-colors hover:border-foreground/40">
          <GitCompareArrowsIcon aria-hidden className="mt-0.5 size-4 shrink-0 text-primary" />
          <span className="flex min-w-0 flex-col gap-0.5 text-sm">
            <span className="font-medium">{card.first} <span className="text-muted-foreground">vs</span> {card.second}</span>
            {card.verdict && <span className="text-xs text-muted-foreground">{card.verdict}</span>}
            <span className="text-xs font-medium text-primary-text">Open the comparison</span>
          </span>
        </Link>
      );
    case "dealers":
      return (
        <Frame title="Dealers">
          {card.items.map((d) => (
            <Row key={d.handle} href={siteUrl(d.handle, ROOT_DOMAIN, PROTOCOL)} external image={d.logoUrl} icon={<StoreIcon />}
              title={d.name} detail={[d.city, d.tagline].filter(Boolean).join(" · ")} />
          ))}
        </Frame>
      );
    case "stations":
      return (
        <Frame title="Stations">
          {card.items.map((s) => (
            <Row key={s.slug} href={`/stations/${s.slug}`} icon={<MapPinIcon />} title={s.name}
              line={s.types.map((type) => type.charAt(0) + type.slice(1).toLowerCase()).join(", ")}
              detail={[s.city, s.openNow ? "Open now" : null, s.distanceKm != null ? `${s.distanceKm} km away` : null,
                s.rating ? `★ ${s.rating.toFixed(1)}` : null].filter(Boolean).join(" · ")} />
          ))}
        </Frame>
      );
    case "rentals":
      return (
        <Frame title="To rent">
          {card.items.map((r) => (
            <Row key={r.slug} href={`/rentals/${r.slug}`} image={r.imageUrl} icon={<KeyRoundIcon />} title={r.title}
              line={r.dailyRate != null ? `${formatPrice(r.dailyRate, "LKR")} a day` : null}
              detail={[r.driverOption ? DRIVER[r.driverOption] ?? null : null, r.city, r.hostName].filter(Boolean).join(" · ")} />
          ))}
        </Frame>
      );
    case "buses":
      return (
        <Frame title="Buses for trips" more={{ href: "/account/trips/new", label: "Plan a trip" }}>
          {card.items.map((b) => (
            <Row key={b.slug} href={`/trips/buses/${b.slug}`} image={b.imageUrl} icon={<BusIcon />} title={b.name}
              line={[b.seats ? `${b.seats} seats` : null, b.perKmRate != null ? `${formatPrice(b.perKmRate, "LKR")} a km` : null]
                .filter(Boolean).join(" · ")}
              detail={[b.city, b.operatorName].filter(Boolean).join(" · ")} />
          ))}
        </Frame>
      );
    case "reading":
      return <Links title="From MarketWave's help and guides" icon={<BookOpenIcon />} items={card.items} />;
    case "account":
      return <Links title={card.title} icon={<UserRoundIcon />} items={card.items} />;
  }
}

function Frame({ title, more, children }: { title: string; more?: { href: string; label: string }; children: ReactNode }) {
  return (
    <section className="flex flex-col border bg-card">
      <h3 className="caps border-b px-3 py-2 text-[0.62rem] text-muted-foreground">{title}</h3>
      <ul className="flex flex-col divide-y">{children}</ul>
      {more && (
        <Link href={more.href} className="flex items-center justify-between border-t px-3 py-2 text-xs font-medium text-primary-text hover:bg-subtle">
          {more.label} <ChevronRightIcon aria-hidden className="size-3.5" />
        </Link>
      )}
    </section>
  );
}

function Row({ href, external, image, icon, title, line, detail }: {
  href: string; external?: boolean; image?: string | null; icon: ReactNode; title: string; line?: string | null; detail?: string;
}) {
  const content = (
    <>
      {image ? (
        <Image src={image} alt="" width={64} height={48} unoptimized className="h-12 w-16 shrink-0 bg-subtle object-cover" />
      ) : (
        <span className="grid h-12 w-16 shrink-0 place-items-center bg-subtle text-muted-foreground [&_svg]:size-4">{icon}</span>
      )}
      <span className="flex min-w-0 flex-col">
        <span className="line-clamp-1 text-sm font-medium">{title}</span>
        {line && <span className="text-sm font-semibold tabular-nums">{line}</span>}
        {detail && <span className="line-clamp-1 text-xs text-muted-foreground">{detail}</span>}
      </span>
    </>
  );
  const className = "flex items-center gap-3 px-3 py-2 transition-colors hover:bg-subtle";
  return (
    <li>
      {external
        ? <a href={href} target="_blank" rel="noopener" className={className}>{content}</a>
        : <Link href={href} className={className}>{content}</Link>}
    </li>
  );
}

function Links({ title, icon, items }: { title: string; icon: ReactNode; items: CardLink[] }) {
  return (
    <section className="flex flex-col border bg-card">
      <h3 className="caps flex items-center gap-1.5 border-b px-3 py-2 text-[0.62rem] text-muted-foreground [&_svg]:size-3.5">
        {icon} {title}
      </h3>
      <ul className="flex flex-col divide-y">
        {items.map((item) => (
          <li key={item.href + item.title}>
            <Link href={item.href} className="flex flex-col px-3 py-2 transition-colors hover:bg-subtle">
              <span className="text-sm font-medium">{item.title}</span>
              {item.detail && <span className="text-xs text-muted-foreground">{item.detail}</span>}
            </Link>
          </li>
        ))}
      </ul>
    </section>
  );
}
