import { ImageIcon, PhoneIcon, QuoteIcon, StarIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { Avatar } from "@/components/ui/avatar";
import { Markdown } from "@/lib/sites/markdown";
import { cn } from "@/lib/utils";
import { Section } from "./section";
import { items, num, str, type BlockRenderProps } from "./types";

export function RichTextBlock({ block }: BlockRenderProps) {
  const center = str(block.props, "align") === "center";
  return (
    <Section heading={str(block.props, "heading")} align={center ? "center" : "left"} narrow={str(block.props, "width", "narrow") === "narrow"}>
      <Markdown text={str(block.props, "body")} className={cn("flex flex-col gap-4 leading-relaxed text-pretty", center && "text-center")} />
    </Section>
  );
}

export function GalleryBlock({ block, context }: BlockRenderProps) {
  const images = items(block.props, "images");
  const columns = num(block.props, "columns", 3);
  return (
    <Section heading={str(block.props, "heading")}>
      {images.length === 0 ? (
        context.editing && (
          <div className="flex flex-col items-center gap-2 rounded-xl border border-dashed border-border-strong py-12 text-muted-foreground">
            <ImageIcon className="size-8" /> Add photos of your showroom, team or events.
          </div>
        )
      ) : (
        <ul className={cn("grid grid-cols-2 gap-3", columns >= 3 && "@3xl:grid-cols-3", columns === 4 && "@5xl:grid-cols-4")}>
          {images.map((image, i) => (
            <li key={i}>
              <figure className="flex flex-col gap-1.5">
                <div className="relative aspect-[4/3] overflow-hidden rounded-lg bg-subtle">
                  <Image src={str(image, "url")} alt={str(image, "caption")} fill unoptimized sizes="33vw" className="object-cover" />
                </div>
                {str(image, "caption") && <figcaption className="text-sm text-muted-foreground">{str(image, "caption")}</figcaption>}
              </figure>
            </li>
          ))}
        </ul>
      )}
    </Section>
  );
}

export function TestimonialsBlock({ block }: BlockRenderProps) {
  return (
    <Section eyebrow={str(block.props, "eyebrow")} heading={str(block.props, "heading")} align="center">
      <ul className="grid grid-cols-1 gap-4 @3xl:grid-cols-2 @5xl:grid-cols-3">
        {items(block.props, "items").map((item, i) => {
          const rating = num(item, "rating", 0);
          return (
            <li key={i} className="flex flex-col gap-3 rounded-xl border bg-card p-6">
              <QuoteIcon className="size-6 text-primary-text" aria-hidden />
              {rating > 0 && (
                <p className="flex gap-0.5 text-accent" aria-label={`${rating} out of 5 stars`}>
                  {Array.from({ length: rating }, (_, star) => <StarIcon key={star} className="size-4 fill-current" aria-hidden />)}
                </p>
              )}
              <blockquote className="flex-1 leading-relaxed whitespace-pre-line">{str(item, "quote")}</blockquote>
              <p className="text-sm">
                <span className="font-semibold">{str(item, "name")}</span>
                {str(item, "detail") && <span className="text-muted-foreground"> · {str(item, "detail")}</span>}
              </p>
            </li>
          );
        })}
      </ul>
    </Section>
  );
}

export function TeamBlock({ block }: BlockRenderProps) {
  return (
    <Section heading={str(block.props, "heading")}>
      <ul className="grid grid-cols-2 gap-4 @3xl:grid-cols-3 @5xl:grid-cols-4">
        {items(block.props, "members").map((member, i) => (
          <li key={i} className="flex flex-col items-center gap-2 rounded-xl border bg-card p-5 text-center">
            {str(member, "photo") ? (
              <span className="relative size-20 overflow-hidden rounded-pill bg-subtle">
                <Image src={str(member, "photo")} alt="" fill unoptimized sizes="80px" className="object-cover" />
              </span>
            ) : (
              <Avatar name={str(member, "name", "?")} className="size-20 text-xl" />
            )}
            <p className="font-semibold">{str(member, "name")}</p>
            {str(member, "role") && <p className="text-sm text-muted-foreground">{str(member, "role")}</p>}
            {str(member, "phone") && (
              <a href={`tel:${str(member, "phone").replace(/[^\d+]/g, "")}`} className="flex items-center gap-1 text-sm text-primary-text hover:underline">
                <PhoneIcon className="size-3.5" /> {str(member, "phone")}
              </a>
            )}
          </li>
        ))}
      </ul>
    </Section>
  );
}

/** Ruled rows that open with + and close with −. Native details/summary: accessible and works without script. */
export function FaqBlock({ block }: BlockRenderProps) {
  return (
    <Section eyebrow={str(block.props, "eyebrow")} heading={str(block.props, "heading")} narrow>
      <div>
        {items(block.props, "items").map((item, i) => (
          <details key={i} open={i === 0} className="group border-t last:border-b">
            <summary className="flex cursor-pointer list-none items-center justify-between gap-4 py-5 text-lg font-semibold [&::-webkit-details-marker]:hidden">
              {str(item, "question")}
              <span aria-hidden className="text-2xl leading-none font-medium text-primary-text group-open:hidden">+</span>
              <span aria-hidden className="hidden text-2xl leading-none font-medium text-primary-text group-open:inline">&minus;</span>
            </summary>
            <p className="max-w-2xl pb-5 leading-relaxed whitespace-pre-line text-muted-foreground">{str(item, "answer")}</p>
          </details>
        ))}
      </div>
    </Section>
  );
}

export function BlogPostsBlock({ block, context }: BlockRenderProps) {
  const posts = context.posts.slice(0, num(block.props, "limit", 3));
  if (posts.length === 0 && !context.editing) return null;
  return (
    <Section heading={str(block.props, "heading")}>
      {posts.length === 0 ? (
        <p className="text-muted-foreground">Your published blog posts will appear here.</p>
      ) : (
        <ul className="grid grid-cols-1 gap-4 @3xl:grid-cols-3">
          {posts.map((post) => (
            <li key={post.slug} className="group relative flex flex-col overflow-hidden rounded-xl border bg-card">
              <div className="relative aspect-[16/9] bg-subtle">
                {post.coverUrl && <Image src={post.coverUrl} alt="" fill unoptimized sizes="33vw" className="object-cover" />}
              </div>
              <div className="flex flex-col gap-2 p-4">
                <h3 className="font-semibold leading-snug">
                  <Link href={`${context.base}/blog/${post.slug}`} className="after:absolute after:inset-0 group-hover:underline">
                    {post.title}
                  </Link>
                </h3>
                {post.excerpt && <p className="line-clamp-3 text-sm text-muted-foreground">{post.excerpt}</p>}
              </div>
            </li>
          ))}
        </ul>
      )}
    </Section>
  );
}
