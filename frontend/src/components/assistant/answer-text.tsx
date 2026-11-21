import Link from "next/link";
import { Fragment } from "react";
import { parseAnswer, type Inline } from "@/lib/assistant/answer";
import { cn } from "@/lib/utils";

/** An answer's words: paragraphs, lists, bold, and links to MarketWave's own pages only. */
export function AnswerText({ text, className }: { text: string; className?: string }) {
  return (
    <div className={cn("flex flex-col gap-2.5 text-sm leading-relaxed", className)}>
      {parseAnswer(text).map((block, index) => {
        if (block.type === "list") {
          const List = block.ordered ? "ol" : "ul";
          return (
            <List key={index} className={cn("flex flex-col gap-1 pl-5", block.ordered ? "list-decimal" : "list-disc")}>
              {block.items.map((item, i) => <li key={i}><Parts parts={item} /></li>)}
            </List>
          );
        }
        return (
          <p key={index} className="text-pretty">
            {block.lines.map((line, i) => (
              <Fragment key={i}>
                {i > 0 && <br />}
                <Parts parts={line} />
              </Fragment>
            ))}
          </p>
        );
      })}
    </div>
  );
}

function Parts({ parts }: { parts: Inline[] }) {
  return parts.map((part, index) => {
    if (part.type === "bold") return <strong key={index} className="font-semibold">{part.text}</strong>;
    if (part.type === "link") {
      return (
        <Link key={index} href={part.href} className="font-medium text-primary-text underline decoration-primary/40 underline-offset-2 hover:decoration-primary">
          {part.text}
        </Link>
      );
    }
    return <Fragment key={index}>{part.text}</Fragment>;
  });
}
