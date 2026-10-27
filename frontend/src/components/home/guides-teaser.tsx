import { ArrowRightIcon } from "lucide-react";
import Link from "next/link";
import { GuideCard } from "@/components/guides/guide-card";
import { Container } from "@/components/ui/container";
import { SectionHeading } from "@/components/ui/headings";
import { getGuides } from "@/lib/guides/server";

/** The three newest Reviews & guides articles; nothing until there are some. */
export async function GuidesTeaser() {
  const { items } = await getGuides(undefined, 0, 3);
  if (items.length === 0) return null;
  return (
    <section aria-labelledby="guides-title" className="border-t py-16 sm:py-24">
      <Container>
        <SectionHeading id="guides-title" eyebrow="Reviews & guides" title="Read before you buy"
          aside={<Link href="/guides" className="inline-flex items-center gap-2 border-b border-current pb-0.5 text-sm font-semibold text-foreground">All articles <ArrowRightIcon className="size-4" /></Link>} />
        <ul className="grid gap-x-6 gap-y-10 md:grid-cols-3">
          {items.map((guide) => (
            <li key={guide.slug}><GuideCard guide={guide} /></li>
          ))}
        </ul>
      </Container>
    </section>
  );
}
