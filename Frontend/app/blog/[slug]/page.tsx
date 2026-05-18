'use client';

import { use } from 'react';
import { useQuery } from '@tanstack/react-query';
import Link from 'next/link';
import { ArrowLeft, Calendar, Tag, User } from 'lucide-react';
import { Skeleton } from '@/components/ui/loading';
import { blogApi } from '@/lib/api/blog';
import { formatDistanceToNow, format } from 'date-fns';

export default function BlogPostPage({ params }: { params: Promise<{ slug: string }> }) {
  const { slug } = use(params);

  const { data: post, isLoading } = useQuery({
    queryKey: ['blog-post', slug],
    queryFn: () => blogApi.getPostBySlug(slug),
  });

  if (isLoading) {
    return (
      <div className="container py-12 max-w-2xl mx-auto">
        <Skeleton className="h-5 w-20 mb-6" />
        <Skeleton className="h-9 w-3/4 mb-3" />
        <Skeleton className="h-4 w-1/3 mb-8" />
        <Skeleton className="w-full h-64 rounded-[14px] mb-8" />
        <div className="space-y-3">
          <Skeleton className="h-4 w-full" />
          <Skeleton className="h-4 w-full" />
          <Skeleton className="h-4 w-3/4" />
          <Skeleton className="h-4 w-full" />
          <Skeleton className="h-4 w-5/6" />
        </div>
      </div>
    );
  }

  if (!post) {
    return (
      <div className="container py-16 text-center">
        <p className="text-sm text-[#6b7280] mb-4">Article not found.</p>
        <Link href="/blog" className="text-sm text-[#1a56db] hover:underline">Back to Blog</Link>
      </div>
    );
  }

  return (
    <div className="container py-12">
      <div className="max-w-2xl mx-auto">
        <Link href="/blog" className="inline-flex items-center gap-1.5 text-sm text-[#6b7280] hover:text-[#0f172a] mb-6">
          <ArrowLeft className="w-4 h-4" />
          Blog
        </Link>

        <article>
          {/* Title */}
          <h1 className="heading-section mb-4 leading-snug">{post.title}</h1>

          {/* Meta */}
          <div className="flex flex-wrap items-center gap-4 text-xs text-[#9ca3af] mb-6">
            {post.author && (
              <span className="flex items-center gap-1">
                <User className="w-3.5 h-3.5" />
                {post.author.firstName} {post.author.lastName}
              </span>
            )}
            {post.publishedAt && (
              <span className="flex items-center gap-1">
                <Calendar className="w-3.5 h-3.5" />
                <time title={formatDistanceToNow(new Date(post.publishedAt), { addSuffix: true })}>
                  {format(new Date(post.publishedAt), 'MMMM d, yyyy')}
                </time>
              </span>
            )}
            {post.tags && post.tags.length > 0 && (
              <div className="flex items-center gap-1.5">
                <Tag className="w-3.5 h-3.5" />
                {post.tags.map((t) => (
                  <span key={t.id} className="text-[#1a56db]">#{t.name}</span>
                ))}
              </div>
            )}
          </div>

          {/* Cover image */}
          {post.coverImageUrl && (
            <div className="rounded-[14px] overflow-hidden mb-8">
              <img
                src={post.coverImageUrl}
                alt={post.title}
                className="w-full object-cover max-h-96"
              />
            </div>
          )}

          {/* Excerpt */}
          {post.excerpt && (
            <p className="text-base text-[#6b7280] italic border-l-2 border-[#1a56db] pl-4 mb-8 leading-relaxed">
              {post.excerpt}
            </p>
          )}

          {/* Content */}
          {post.content ? (
            <div
              className="prose prose-sm max-w-none text-[#374151] leading-relaxed
                prose-headings:text-[#0f172a] prose-headings:font-semibold
                prose-a:text-[#1a56db] prose-a:no-underline hover:prose-a:underline
                prose-img:rounded-[10px] prose-blockquote:border-[#1a56db] prose-blockquote:text-[#6b7280]
                prose-code:text-[#1a56db] prose-code:bg-[#f0f4ff] prose-code:px-1.5 prose-code:py-0.5 prose-code:rounded"
              dangerouslySetInnerHTML={{ __html: post.content }}
            />
          ) : (
            <p className="text-sm text-[#9ca3af]">Content not available.</p>
          )}

          {/* Tags footer */}
          {post.tags && post.tags.length > 0 && (
            <div className="flex flex-wrap gap-2 mt-10 pt-6 border-t border-black/[0.06]">
              {post.tags.map((t) => (
                <span
                  key={t.id}
                  className="flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-medium bg-[#f0f4ff] text-[#1a56db]"
                >
                  <Tag className="w-3 h-3" />
                  {t.name}
                </span>
              ))}
            </div>
          )}
        </article>
      </div>
    </div>
  );
}
