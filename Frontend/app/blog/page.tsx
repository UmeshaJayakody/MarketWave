'use client';

import { useState } from 'react';
import Link from 'next/link';
import { useQuery } from '@tanstack/react-query';
import { Search, Calendar, Tag } from 'lucide-react';
import { Input } from '@/components/ui/input';
import { Pagination } from '@/components/ui/pagination';
import { EmptyState } from '@/components/ui/empty-state';
import { Skeleton } from '@/components/ui/loading';
import { blogApi } from '@/lib/api/blog';
import { formatDistanceToNow } from 'date-fns';
import { cn } from '@/lib/utils/cn';

export default function BlogPage() {
  const [page, setPage] = useState(1);
  const [q, setQ] = useState('');

  const { data, isLoading } = useQuery({
    queryKey: ['blog-posts', page, q],
    queryFn: () => blogApi.getPosts({ page: page - 1, q: q || undefined }),
    staleTime: 60_000,
  });

  const { data: tags } = useQuery({ queryKey: ['blog-tags'], queryFn: blogApi.getTags });

  const posts = data?.content ?? [];

  return (
    <div className="container py-12">
      <div className="max-w-3xl mx-auto">
        <div className="text-center mb-10">
          <h1 className="heading-section mb-3">MarketWave Blog</h1>
          <p className="text-[#6b7280] text-sm">Vehicle reviews, buying guides, and marketplace news.</p>
        </div>

        <div className="mb-6">
          <Input
            placeholder="Search articles..."
            value={q}
            onChange={(e) => setQ(e.target.value)}
            icon={<Search className="w-4 h-4" />}
          />
        </div>

        {tags && tags.length > 0 && (
          <div className="flex flex-wrap gap-2 mb-8">
            {tags.map((tag) => (
              <span key={tag.id} className="flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-medium bg-[#f0f4ff] text-[#1a56db] cursor-pointer hover:bg-[#e8f0fe]">
                <Tag className="w-3 h-3" />
                {tag.name}
              </span>
            ))}
          </div>
        )}

        {isLoading ? (
          <div className="space-y-5">
            {Array.from({ length: 4 }).map((_, i) => (
              <div key={i} className="glass-card p-5 flex gap-4">
                <Skeleton className="w-28 h-20 rounded-[10px] shrink-0" />
                <div className="flex-1 space-y-2">
                  <Skeleton className="h-4 w-3/4" />
                  <Skeleton className="h-3 w-full" />
                  <Skeleton className="h-3 w-1/2" />
                </div>
              </div>
            ))}
          </div>
        ) : posts.length === 0 ? (
          <EmptyState title="No articles yet" description="Check back soon for vehicle reviews and guides." />
        ) : (
          <div className="space-y-5">
            {posts.map((post) => (
              <Link key={post.id} href={`/blog/${post.slug}`}>
                <article className="glass-card p-5 flex gap-5 group">
                  {post.coverImageUrl && (
                    <div className="w-28 h-20 rounded-[10px] overflow-hidden shrink-0">
                      <img src={post.coverImageUrl} alt={post.title} className="w-full h-full object-cover group-hover:scale-105 transition-transform duration-300" />
                    </div>
                  )}
                  <div className="flex-1 min-w-0">
                    <h2 className="text-base font-semibold text-[#0f172a] group-hover:text-[#1a56db] transition-colors line-clamp-2 mb-1.5">
                      {post.title}
                    </h2>
                    {post.excerpt && (
                      <p className="text-sm text-[#6b7280] line-clamp-2 mb-2">{post.excerpt}</p>
                    )}
                    <div className="flex items-center gap-3 text-xs text-[#9ca3af]">
                      {post.publishedAt && (
                        <span className="flex items-center gap-1">
                          <Calendar className="w-3.5 h-3.5" />
                          {formatDistanceToNow(new Date(post.publishedAt), { addSuffix: true })}
                        </span>
                      )}
                      {post.tags?.slice(0, 2).map((t) => (
                        <span key={t.id} className="text-[#1a56db]">#{t.name}</span>
                      ))}
                    </div>
                  </div>
                </article>
              </Link>
            ))}
          </div>
        )}

        {(data?.totalPages ?? 1) > 1 && (
          <div className="flex justify-center mt-8">
            <Pagination page={page} totalPages={data!.totalPages} onPageChange={setPage} />
          </div>
        )}
      </div>
    </div>
  );
}
