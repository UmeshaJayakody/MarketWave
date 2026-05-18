'use client';

import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { FileText, Plus, Globe, Pencil, Trash2, Eye } from 'lucide-react';
import Link from 'next/link';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Textarea } from '@/components/ui/textarea';
import { StatusBadge } from '@/components/ui/badge';
import { Skeleton } from '@/components/ui/loading';
import { EmptyState } from '@/components/ui/empty-state';
import { Modal } from '@/components/ui/modal';
import { blogApi } from '@/lib/api/blog';
import { formatDistanceToNow } from 'date-fns';
import type { BlogPost } from '@/lib/types';

const schema = z.object({
  title: z.string().min(3, 'Title is required'),
  slug: z.string().min(3, 'Slug is required').regex(/^[a-z0-9-]+$/, 'Only lowercase letters, numbers and hyphens'),
  excerpt: z.string().optional(),
  content: z.string().min(10, 'Content is required'),
  coverImageUrl: z.string().url('Invalid URL').optional().or(z.literal('')),
});
type FormData = z.infer<typeof schema>;

function slugify(text: string) {
  return text.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '');
}

export default function AdminBlogPage() {
  const qc = useQueryClient();
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<BlogPost | null>(null);

  const { data, isLoading } = useQuery({
    queryKey: ['admin-blog'],
    queryFn: () => blogApi.getPosts({ page: 0 }),
    staleTime: 30_000,
  });

  const { register, handleSubmit, reset, setValue, watch, formState: { errors, isSubmitting } } = useForm<FormData>({
    resolver: zodResolver(schema),
  });

  const title = watch('title');

  function openCreate() {
    setEditing(null);
    reset({ title: '', slug: '', excerpt: '', content: '', coverImageUrl: '' });
    setModalOpen(true);
  }

  function openEdit(post: BlogPost) {
    setEditing(post);
    reset({
      title: post.title,
      slug: post.slug,
      excerpt: post.excerpt ?? '',
      content: post.content ?? '',
      coverImageUrl: post.coverImageUrl ?? '',
    });
    setModalOpen(true);
  }

  const saveMutation = useMutation({
    mutationFn: (data: FormData) =>
      editing ? blogApi.adminUpdate(editing.id, data) : blogApi.adminCreate(data),
    onSuccess: () => {
      toast.success(editing ? 'Post updated' : 'Post created');
      qc.invalidateQueries({ queryKey: ['admin-blog'] });
      setModalOpen(false);
    },
    onError: () => toast.error('Failed to save post'),
  });

  const publishMutation = useMutation({
    mutationFn: (id: string) => blogApi.adminPublish(id),
    onSuccess: () => { toast.success('Post published'); qc.invalidateQueries({ queryKey: ['admin-blog'] }); },
    onError: () => toast.error('Failed to publish'),
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => blogApi.adminDelete(id),
    onSuccess: () => { toast.success('Post deleted'); qc.invalidateQueries({ queryKey: ['admin-blog'] }); },
    onError: () => toast.error('Failed to delete'),
  });

  const posts = data?.content ?? [];

  return (
    <div className="container py-8">
      <div className="flex items-center justify-between mb-6">
        <div className="flex items-center gap-3">
          <div className="w-9 h-9 rounded-xl bg-[#fff7ed] flex items-center justify-center">
            <FileText className="w-5 h-5 text-[#d97706]" />
          </div>
          <div>
            <h1 className="text-xl font-bold text-[#0f172a]">Blog CMS</h1>
            <p className="text-sm text-[#6b7280]">Create and manage blog articles</p>
          </div>
        </div>
        <Button onClick={openCreate}>
          <Plus className="w-4 h-4" />
          New Post
        </Button>
      </div>

      {isLoading ? (
        <div className="space-y-3">
          {Array.from({ length: 4 }).map((_, i) => <Skeleton key={i} className="h-16 rounded-[14px]" />)}
        </div>
      ) : posts.length === 0 ? (
        <EmptyState
          icon={<FileText className="w-7 h-7 text-[#d97706]/60" />}
          title="No posts yet"
          description="Create your first blog article."
          action={<Button onClick={openCreate}><Plus className="w-4 h-4" />New Post</Button>}
        />
      ) : (
        <div className="glass-card overflow-hidden">
          <table className="w-full">
            <thead>
              <tr className="border-b border-black/[0.06]">
                <th className="text-left text-xs font-medium text-[#9ca3af] px-4 py-3">Title</th>
                <th className="text-left text-xs font-medium text-[#9ca3af] px-4 py-3 hidden md:table-cell">Slug</th>
                <th className="text-left text-xs font-medium text-[#9ca3af] px-4 py-3 hidden lg:table-cell">Updated</th>
                <th className="text-left text-xs font-medium text-[#9ca3af] px-4 py-3">Status</th>
                <th className="text-right text-xs font-medium text-[#9ca3af] px-4 py-3">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-black/[0.04]">
              {posts.map((post) => (
                <tr key={post.id} className="hover:bg-black/[0.015]">
                  <td className="px-4 py-3">
                    <p className="text-sm font-medium text-[#0f172a] line-clamp-1">{post.title}</p>
                    {post.excerpt && <p className="text-xs text-[#9ca3af] line-clamp-1">{post.excerpt}</p>}
                  </td>
                  <td className="px-4 py-3 text-xs text-[#9ca3af] font-mono hidden md:table-cell">{post.slug}</td>
                  <td className="px-4 py-3 text-xs text-[#9ca3af] hidden lg:table-cell">
                    {post.updatedAt ? formatDistanceToNow(new Date(post.updatedAt), { addSuffix: true }) : '—'}
                  </td>
                  <td className="px-4 py-3">
                    <StatusBadge status={post.publishedAt ? 'ACTIVE' : 'PENDING'} />
                  </td>
                  <td className="px-4 py-3">
                    <div className="flex items-center justify-end gap-1.5">
                      {post.publishedAt && (
                        <Link href={`/blog/${post.slug}`} target="_blank">
                          <Button size="sm" variant="ghost" title="View post">
                            <Eye className="w-3.5 h-3.5" />
                          </Button>
                        </Link>
                      )}
                      {!post.publishedAt && (
                        <Button
                          size="sm"
                          variant="outline"
                          onClick={() => publishMutation.mutate(post.id)}
                          loading={publishMutation.isPending}
                        >
                          <Globe className="w-3.5 h-3.5" />
                          Publish
                        </Button>
                      )}
                      <Button size="sm" variant="ghost" onClick={() => openEdit(post)}>
                        <Pencil className="w-3.5 h-3.5" />
                      </Button>
                      <Button
                        size="sm"
                        variant="ghost"
                        className="text-red-500 hover:bg-red-50"
                        onClick={() => { if (confirm('Delete this post?')) deleteMutation.mutate(post.id); }}
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                      </Button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <Modal
        isOpen={modalOpen}
        onClose={() => setModalOpen(false)}
        title={editing ? 'Edit Post' : 'New Post'}
        footer={
          <Button form="blog-form" type="submit" loading={isSubmitting || saveMutation.isPending}>
            {editing ? 'Save Changes' : 'Create Post'}
          </Button>
        }
      >
        <form
          id="blog-form"
          onSubmit={handleSubmit((d) => saveMutation.mutate(d))}
          className="space-y-4"
        >
          <div>
            <Label required>Title</Label>
            <Input
              placeholder="Article title"
              {...register('title')}
              error={errors.title?.message}
              className="mt-1.5"
              onChange={(e) => {
                setValue('title', e.target.value);
                if (!editing) setValue('slug', slugify(e.target.value));
              }}
            />
          </div>
          <div>
            <Label required>Slug</Label>
            <Input
              placeholder="article-slug"
              {...register('slug')}
              error={errors.slug?.message}
              className="mt-1.5 font-mono text-sm"
            />
          </div>
          <div>
            <Label>Cover Image URL</Label>
            <Input
              placeholder="https://..."
              {...register('coverImageUrl')}
              error={errors.coverImageUrl?.message}
              className="mt-1.5"
            />
          </div>
          <div>
            <Label>Excerpt</Label>
            <Textarea
              placeholder="Brief summary for listing cards..."
              {...register('excerpt')}
              rows={2}
              className="mt-1.5"
            />
          </div>
          <div>
            <Label required>Content (HTML)</Label>
            <Textarea
              placeholder="<p>Article content...</p>"
              {...register('content')}
              error={errors.content?.message}
              rows={8}
              className="mt-1.5 font-mono text-xs"
            />
          </div>
        </form>
      </Modal>
    </div>
  );
}
