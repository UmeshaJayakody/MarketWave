import { Fragment, type ReactNode } from "react";

/**
 * The small Markdown subset dealers write in (text blocks, blog posts): paragraphs,
 * "## " headings, "- " lists and **bold**. Rendered into React elements, never as HTML, so
 * nothing an author types can become markup or script.
 */
export function Markdown({ text, className }: { text: string; className?: string }) {
  const blocks = text.replace(/\r\n/g, "\n").split(/\n{2,}/).map((block) => block.trim()).filter(Boolean);
  return (
    <div className={className}>
      {blocks.map((block, index) => {
        const lines = block.split("\n");
        if (lines.every((line) => /^[-*] /.test(line))) {
          return (
            <ul key={index} className="list-disc space-y-1 pl-5">
              {lines.map((line, i) => <li key={i}>{inline(line.slice(2))}</li>)}
            </ul>
          );
        }
        const heading = /^(#{2,3}) (.+)$/.exec(block);
        if (heading && lines.length === 1) {
          return heading[1] === "##"
            ? <h2 key={index} className="text-xl font-semibold">{inline(heading[2])}</h2>
            : <h3 key={index} className="text-lg font-semibold">{inline(heading[2])}</h3>;
        }
        return (
          <p key={index}>
            {lines.map((line, i) => (
              <Fragment key={i}>
                {i > 0 && <br />}
                {inline(line)}
              </Fragment>
            ))}
          </p>
        );
      })}
    </div>
  );
}

/** **bold** spans within a line. */
function inline(text: string): ReactNode[] {
  return text.split(/(\*\*[^*]+\*\*)/g).filter(Boolean).map((part, index) =>
    part.startsWith("**") && part.endsWith("**") ? <strong key={index}>{part.slice(2, -2)}</strong> : part,
  );
}
