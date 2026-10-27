import { ArrowLeftIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { RelativeTime } from "@/components/ui/relative-time";
import { Markdown } from "@/lib/sites/markdown";
import type { BlogPostSummary, BlogPostView } from "@/lib/sites/types";

export function DealerBlogIndex({ posts, base }: { posts: BlogPostSummary[]; base: string }) {
  return (
    <section className="mx-auto flex max-w-4xl flex-col gap-6 px-4 py-12 @3xl:px-8">
      <h1 className="text-3xl font-bold tracking-tight">Blog</h1>
      {posts.length === 0 ? (
        <p className="text-muted-foreground">No posts yet.</p>
      ) : (
        <ul className="flex flex-col divide-y">
          {posts.map((post) => (
            <li key={post.slug} className="flex flex-col gap-1 py-5">
              <Link href={`${base}/blog/${post.slug}`} className="text-xl font-semibold hover:text-primary">{post.title}</Link>
              {post.publishedAt && <p className="text-sm text-muted-foreground"><RelativeTime iso={post.publishedAt} /></p>}
              {post.excerpt && <p className="text-muted-foreground">{post.excerpt}</p>}
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}

export function DealerBlogPost({ post, base }: { post: BlogPostView; base: string }) {
  return (
    <article className="mx-auto flex max-w-3xl flex-col gap-6 px-4 py-12 @3xl:px-8">
      <Link href={`${base}/blog`} className="flex w-fit items-center gap-1 text-sm text-muted-foreground hover:text-foreground">
        <ArrowLeftIcon className="size-4" /> All posts
      </Link>
      <header className="flex flex-col gap-2">
        <h1 className="text-3xl font-bold tracking-tight text-balance @3xl:text-4xl">{post.title}</h1>
        {post.publishedAt && <p className="text-sm text-muted-foreground"><RelativeTime iso={post.publishedAt} /></p>}
      </header>
      {post.coverUrl && (
        <div className="relative aspect-[16/9] overflow-hidden rounded-xl bg-muted">
          <Image src={post.coverUrl} alt="" fill unoptimized priority className="object-cover" />
        </div>
      )}
      <Markdown text={post.body} className="flex flex-col gap-4 text-lg leading-relaxed" />
    </article>
  );
}
