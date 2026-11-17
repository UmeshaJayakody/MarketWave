"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowLeftIcon, PencilIcon, PlusIcon, Trash2Icon } from "lucide-react";
import Link from "next/link";
import { useState } from "react";
import { toast } from "sonner";
import { LogoLoader } from "@/components/layout/logo-loader";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Dialog, DialogContent, DialogDescription, DialogTitle } from "@/components/ui/dialog";
import { FormField } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { RelativeTime } from "@/components/ui/relative-time";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage } from "@/lib/api/problem";
import { blogApi, storesApi } from "@/lib/sites/api";
import type { BlogPostView } from "@/lib/sites/types";
import { useUnsavedChangesGuard } from "@/lib/use-unsaved-changes-guard";
import { StoreImageInput } from "./store-image-input";

/** Write, publish and remove the store's blog posts. */
export function BlogManager() {
  const queryClient = useQueryClient();
  const mine = useQuery({ queryKey: ["stores", "mine"], queryFn: storesApi.mine });
  const store = mine.data?.find((s) => s.role === "OWNER") ?? mine.data?.[0];
  const posts = useQuery({ queryKey: ["blog", store?.id], queryFn: () => blogApi.list(store!.id), enabled: Boolean(store) });
  const [editing, setEditing] = useState<BlogPostView | "new" | null>(null);

  if (mine.isPending || (store && posts.isPending)) return <LogoLoader className="min-h-[50vh]" />;
  if (!store) return <p className="text-muted-foreground">Open a store first. <Link href="/dealers/join" className="text-primary underline">Get started</Link></p>;
  if (posts.isError) return <Alert variant="error">{errorMessage(posts.error)}</Alert>;

  const refresh = () => queryClient.invalidateQueries({ queryKey: ["blog", store.id] });
  const togglePublished = async (post: BlogPostView) => {
    try {
      await blogApi.publish(store.id, post.id, post.status !== "PUBLISHED");
      toast.success(post.status === "PUBLISHED" ? "Taken off the website" : "Published on your website");
      await refresh();
    } catch (error) {
      toast.error(errorMessage(error));
    }
  };

  return (
    <div className="flex flex-col gap-4">
      <Link href="/seller/store" className="flex w-fit items-center gap-1 text-sm text-muted-foreground hover:text-foreground"><ArrowLeftIcon className="size-4" /> Store</Link>
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="text-[1.75rem] leading-tight font-bold tracking-[-0.035em]">Blog</h2>
        <Button onClick={() => setEditing("new")}><PlusIcon /> New post</Button>
      </div>
      {posts.data!.length === 0 ? (
        <Card className="items-center gap-2 py-10 text-center">
          <p className="font-semibold">No posts yet</p>
          <p className="max-w-md text-sm text-muted-foreground">Buying guides, new arrivals, maintenance tips: posts help buyers find you on search engines.</p>
        </Card>
      ) : (
        <ul className="flex flex-col gap-3">
          {posts.data!.map((post) => (
            <li key={post.id}>
              <Card className="flex-row flex-wrap items-center justify-between gap-3 p-4">
                <div className="min-w-0">
                  <p className="font-semibold">{post.title}</p>
                  <p className="text-xs text-muted-foreground">
                    <Badge variant={post.status === "PUBLISHED" ? "success" : "outline"}>{post.status === "PUBLISHED" ? "Published" : "Draft"}</Badge>{" "}
                    Updated <RelativeTime iso={post.updatedAt} />
                  </p>
                </div>
                <div className="flex gap-2">
                  <Button size="sm" variant="outline" onClick={() => setEditing(post)}><PencilIcon /> Edit</Button>
                  <Button size="sm" variant="outline" onClick={() => togglePublished(post)}>{post.status === "PUBLISHED" ? "Unpublish" : "Publish"}</Button>
                  <ConfirmDialog
                    trigger={<Button size="sm" variant="ghost" className="text-destructive" aria-label={`Delete ${post.title}`}><Trash2Icon /></Button>}
                    title="Delete this post?" description={`“${post.title}” will be removed from your website.`} confirmLabel="Delete" destructive
                    onConfirm={async () => {
                      try {
                        await blogApi.remove(store.id, post.id);
                        await refresh();
                      } catch (error) {
                        toast.error(errorMessage(error));
                      }
                    }}
                  />
                </div>
              </Card>
            </li>
          ))}
        </ul>
      )}
      {editing && <PostDialog storeId={store.id} post={editing === "new" ? null : editing} onClose={() => setEditing(null)} onSaved={refresh} />}
    </div>
  );
}

function PostDialog({ storeId, post, onClose, onSaved }: { storeId: string; post: BlogPostView | null; onClose: () => void; onSaved: () => void }) {
  const [title, setTitle] = useState(post?.title ?? "");
  const [excerpt, setExcerpt] = useState(post?.excerpt ?? "");
  const [body, setBody] = useState(post?.body ?? "");
  const [coverUrl, setCoverUrl] = useState(post?.coverUrl ?? "");
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const dirty = title !== (post?.title ?? "") || excerpt !== (post?.excerpt ?? "") || body !== (post?.body ?? "") || coverUrl !== (post?.coverUrl ?? "");
  // Escape, the close button or a click outside would drop the post: ask first.
  const mayClose = useUnsavedChangesGuard(dirty && !saving);

  const save = async () => {
    setSaving(true);
    setError(null);
    const input = { title: title.trim(), excerpt: excerpt.trim() || undefined, body, coverUrl: coverUrl || undefined };
    try {
      if (post) await blogApi.update(storeId, post.id, input);
      else await blogApi.create(storeId, input);
      toast.success(post ? "Post saved" : "Draft saved. Publish it when it is ready.");
      onSaved();
      onClose();
    } catch (failure) {
      setError(errorMessage(failure));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Dialog open onOpenChange={(open) => !open && mayClose() && onClose()}>
      <DialogContent className="max-w-2xl">
        <DialogTitle>{post ? "Edit post" : "New post"}</DialogTitle>
        <DialogDescription>Write in plain text: ## for a heading, - for a list, **bold**.</DialogDescription>
        {error && <Alert variant="error">{error}</Alert>}
        <FormField id="post-title" label="Title"><Input id="post-title" maxLength={160} value={title} onChange={(event) => setTitle(event.target.value)} /></FormField>
        <FormField id="post-excerpt" label="Summary (shown in lists)"><Input id="post-excerpt" maxLength={300} value={excerpt} onChange={(event) => setExcerpt(event.target.value)} /></FormField>
        <StoreImageInput id="post-cover" storeId={storeId} label="Cover photo" value={coverUrl} onChange={(value) => setCoverUrl(value ?? "")} />
        <FormField id="post-body" label="Post"><Textarea id="post-body" rows={12} maxLength={20_000} value={body} onChange={(event) => setBody(event.target.value)} /></FormField>
        <Button onClick={save} pending={saving} disabled={title.trim().length < 4 || !body.trim()}>Save</Button>
      </DialogContent>
    </Dialog>
  );
}
