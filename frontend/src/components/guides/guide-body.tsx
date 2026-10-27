import { Markdown } from "@/lib/sites/markdown";

/** An article's text, as readers see it (the editor's preview uses the same). */
export function GuideBody({ text }: { text: string }) {
  return (
    <Markdown text={text}
      className="flex flex-col gap-5 text-[1.0625rem] leading-relaxed [&_h2]:mt-5 [&_h2]:text-2xl [&_h2]:font-bold [&_h2]:tracking-[-0.03em] [&_h3]:mt-3 [&_li]:pl-1 [&_strong]:font-semibold [&_ul]:space-y-2 [&_ul]:marker:text-primary" />
  );
}
