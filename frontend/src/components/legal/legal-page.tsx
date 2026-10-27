import type { ReactNode } from "react";
import { Container } from "@/components/ui/container";
import { PageHeader } from "@/components/ui/headings";

export type LegalSection = { id: string; title: string; body: ReactNode };

/**
 * Terms and privacy: numbered sections with a contents list that stays in view on wide
 * screens, and a fixed "last updated" date (changed by hand when the text changes).
 */
export function LegalPage({
  title,
  description,
  updated,
  sections,
}: {
  title: string;
  description: ReactNode;
  updated: string;
  sections: LegalSection[];
}) {
  return (
    <>
      <PageHeader eyebrow={`Last updated ${updated}`} title={title} description={description} />
      <Container className="grid gap-10 pt-10 pb-20 lg:grid-cols-[240px_1fr] lg:gap-16 lg:pt-14">
        <nav aria-label="Contents" className="lg:sticky lg:top-[calc(var(--header-h)+2rem)] lg:self-start">
          <p className="caps mb-3 text-muted-foreground">Contents</p>
          <ol className="flex flex-col border-l text-sm">
            {sections.map((section, index) => (
              <li key={section.id}>
                <a href={`#${section.id}`}
                  className="-ml-px flex gap-2.5 border-l border-transparent py-1.5 pl-4 text-muted-foreground transition-colors hover:border-foreground hover:text-foreground">
                  <span className="font-mono text-xs tabular-nums">{String(index + 1).padStart(2, "0")}</span>
                  {section.title}
                </a>
              </li>
            ))}
          </ol>
        </nav>
        <div className="flex max-w-3xl flex-col gap-12">
          {sections.map((section, index) => (
            <section key={section.id} id={section.id} aria-labelledby={`${section.id}-title`} className="flex flex-col gap-4">
              <h2 id={`${section.id}-title`} className="heading flex items-baseline gap-3">
                <span className="font-mono text-sm font-normal text-primary tabular-nums">{String(index + 1).padStart(2, "0")}</span>
                {section.title}
              </h2>
              <div className="flex flex-col gap-3 leading-relaxed text-muted-foreground [&_li]:pl-1 [&_strong]:text-foreground [&_ul]:list-disc [&_ul]:space-y-1.5 [&_ul]:pl-5">
                {section.body}
              </div>
            </section>
          ))}
        </div>
      </Container>
    </>
  );
}
