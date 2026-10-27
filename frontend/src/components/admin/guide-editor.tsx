"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { EyeIcon, PencilLineIcon, SaveIcon, StarIcon } from "lucide-react";
import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { useState } from "react";
import { toast } from "sonner";
import { GuideBody } from "@/components/guides/guide-body";
import { StoreImageInput } from "@/components/sites/store-image-input";
import { Alert } from "@/components/ui/alert";
import { BackLink } from "@/components/ui/back-link";
import { Button } from "@/components/ui/button";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { describedBy, FormField } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import { OptionCard } from "@/components/ui/option-card";
import { QueryState } from "@/components/ui/query-state";
import { SegmentedControl } from "@/components/ui/segmented-control";
import { Skeleton } from "@/components/ui/skeleton";
import { StatusBadge } from "@/components/ui/status-badge";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage, isApiError } from "@/lib/api/problem";
import { guideKeys, guidesAdminApi, type GuideInput } from "@/lib/guides/api";
import { GUIDE_CATEGORIES, type GuideCategory, type GuideView } from "@/lib/guides/types";
import { useUnsavedChangesGuard } from "@/lib/use-unsaved-changes-guard";

type Draft = {
  title: string;
  excerpt: string;
  body: string;
  coverUrl: string;
  category: GuideCategory;
  brandSlug: string;
  modelSlug: string;
  byline: string;
  featured: boolean;
};

const EMPTY: Draft = {
  title: "", excerpt: "", body: "", coverUrl: "", category: "BUYING_GUIDE", brandSlug: "", modelSlug: "",
  byline: "MarketWave editors", featured: false,
};

const SLUG = /^[a-z0-9]+(-[a-z0-9]+)*$/;

const fromGuide = (guide: GuideView): Draft => ({
  title: guide.title, excerpt: guide.excerpt ?? "", body: guide.body, coverUrl: guide.coverUrl ?? "", category: guide.category,
  brandSlug: guide.brandSlug ?? "", modelSlug: guide.modelSlug ?? "", byline: guide.byline, featured: guide.featured,
});

const toInput = (draft: Draft): GuideInput => ({
  title: draft.title.trim(),
  excerpt: draft.excerpt.trim() || undefined,
  body: draft.body,
  coverUrl: draft.coverUrl || undefined,
  category: draft.category,
  brandSlug: draft.brandSlug.trim() || undefined,
  modelSlug: draft.modelSlug.trim() || undefined,
  byline: draft.byline.trim() || undefined,
  featured: draft.featured,
});

function problems(draft: Draft): Partial<Record<keyof Draft, string>> {
  const result: Partial<Record<keyof Draft, string>> = {};
  const title = draft.title.trim();
  if (title.length < 4 || title.length > 160) result.title = "A title needs 4 to 160 characters";
  if (!draft.body.trim()) result.body = "Write the article";
  if (draft.brandSlug && !SLUG.test(draft.brandSlug.trim())) result.brandSlug = "Lower-case letters, digits and dashes, as in mercedes-benz";
  if (draft.modelSlug && !SLUG.test(draft.modelSlug.trim())) result.modelSlug = "As in g-class or aqua";
  if (draft.modelSlug && !draft.brandSlug) result.brandSlug = "Add the make for this model";
  return result;
}

/** The article in the address (/admin/guides/{id}). */
export function GuideEditorFromRoute() {
  const { id } = useParams<{ id: string }>();
  return <GuideEditorPage id={id} />;
}

/** Loads an article for editing; "new" starts a blank one. */
export function GuideEditorPage({ id }: { id: string | "new" }) {
  const query = useQuery({ queryKey: guideKeys.one(id), queryFn: () => guidesAdminApi.get(id), enabled: id !== "new" });
  if (id === "new") return <GuideEditor guide={null} />;
  return (
    <QueryState query={query} loading={<Skeleton className="h-[640px] w-full rounded-xl" />}>
      {(guide) => <GuideEditor key={`${guide.id}-${guide.version}`} guide={guide} />}
    </QueryState>
  );
}

function GuideEditor({ guide }: { guide: GuideView | null }) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const [saved, setSaved] = useState<GuideView | null>(guide);
  const [initial, setInitial] = useState<Draft>(guide ? fromGuide(guide) : EMPTY);
  const [draft, setDraft] = useState<Draft>(initial);
  const [view, setView] = useState<"write" | "preview">("write");
  const [saving, setSaving] = useState(false);
  const [touched, setTouched] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);

  const dirty = JSON.stringify(draft) !== JSON.stringify(initial);
  useUnsavedChangesGuard(dirty);
  const errors = touched ? problems(draft) : {};
  const set = <K extends keyof Draft>(key: K, value: Draft[K]) => setDraft((current) => ({ ...current, [key]: value }));

  const afterSave = async (next: GuideView) => {
    setSaved(next);
    const values = fromGuide(next);
    setInitial(values);
    setDraft(values);
    await queryClient.invalidateQueries({ queryKey: guideKeys.all });
  };

  const save = async () => {
    setTouched(true);
    if (Object.keys(problems(draft)).length > 0) return;
    setSaving(true);
    setFormError(null);
    try {
      if (saved) {
        await afterSave(await guidesAdminApi.update(saved.id, toInput(draft), saved.version));
        toast.success("Saved");
      } else {
        const created = await guidesAdminApi.create(toInput(draft));
        await afterSave(created);
        toast.success("Draft saved. Publish it when it is ready.");
        router.replace(`/admin/guides/${created.id}`);
      }
    } catch (error) {
      setFormError(isApiError(error) && error.code === "STALE_VERSION"
        ? "Someone else saved this article since you opened it. Copy your changes, then reload the page to see theirs."
        : errorMessage(error));
    } finally {
      setSaving(false);
    }
  };

  const publish = async (published: boolean) => {
    if (!saved) return;
    try {
      await afterSave(await guidesAdminApi.publish(saved.id, published));
      toast.success(published ? "Published on Reviews & guides" : "Taken off Reviews & guides");
    } catch (error) {
      toast.error(errorMessage(error));
    }
  };

  const live = saved?.status === "PUBLISHED";

  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-col gap-3">
        <BackLink href="/admin/guides">All articles</BackLink>
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex min-w-0 items-center gap-3">
            <h2 className="heading truncate">{saved ? "Edit article" : "New article"}</h2>
            {saved && <StatusBadge tone={live ? "live" : "draft"}>{live ? "Published" : "Draft"}</StatusBadge>}
            {dirty && <span className="text-xs text-muted-foreground">Unsaved changes</span>}
          </div>
          <div className="flex flex-wrap gap-2">
            {live && saved && (
              <Button variant="ghost" asChild><Link href={`/guides/${saved.slug}`} target="_blank"><EyeIcon /> View</Link></Button>
            )}
            {saved && (live ? (
              <ConfirmDialog trigger={<Button variant="outline" disabled={dirty}>Unpublish</Button>}
                title="Take this article off the site?" confirmLabel="Unpublish"
                description="Readers will no longer find it. You can publish it again any time."
                onConfirm={() => publish(false)} />
            ) : (
              <ConfirmDialog trigger={<Button variant="outline" disabled={dirty}>Publish</Button>}
                title="Publish this article?" confirmLabel="Publish"
                description="It appears on Reviews & guides, and on the home page if it is among the newest."
                onConfirm={() => publish(true)} />
            ))}
            <Button onClick={save} pending={saving} disabled={!dirty && Boolean(saved)}><SaveIcon /> Save</Button>
          </div>
        </div>
        {dirty && saved && <p className="text-xs text-muted-foreground">Save your changes before publishing or unpublishing.</p>}
      </div>

      {formError && <Alert variant="error">{formError}</Alert>}

      <div className="grid gap-8 xl:grid-cols-[minmax(0,1fr)_300px]">
        <div className="flex min-w-0 flex-col gap-5">
          <FormField id="guide-title" label="Title" error={errors.title}>
            <Input maxLength={160} value={draft.title} onChange={(event) => set("title", event.target.value)}
              {...describedBy("guide-title", errors.title)} />
          </FormField>
          <FormField id="guide-excerpt" label="Summary" hint="One or two sentences, shown in lists and search results.">
            <Textarea rows={2} maxLength={300} value={draft.excerpt} onChange={(event) => set("excerpt", event.target.value)}
              {...describedBy("guide-excerpt")} />
          </FormField>

          <div className="flex flex-col gap-2">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <span className="caps text-muted-foreground">Article</span>
              <SegmentedControl label="Editor view" value={view} onValueChange={setView}
                segments={[
                  { value: "write", label: "Write", icon: <PencilLineIcon /> },
                  { value: "preview", label: "Preview", icon: <EyeIcon /> },
                ]} />
            </div>
            {view === "write" ? (
              <FormField id="guide-body" label={<span className="sr-only">Article text</span>} error={errors.body}
                hint="## for a heading, ### for a smaller one, - for a list item, **bold**. Leave a blank line between paragraphs.">
                <Textarea rows={22} maxLength={40_000} value={draft.body} onChange={(event) => set("body", event.target.value)}
                  className="font-mono text-sm leading-relaxed" {...describedBy("guide-body", errors.body)} />
              </FormField>
            ) : (
              <div className="min-h-96 rounded-xl border bg-card p-6 sm:p-8">
                {draft.body.trim() ? <GuideBody text={draft.body} /> : <p className="text-muted-foreground">Nothing written yet.</p>}
              </div>
            )}
          </div>
        </div>

        <aside className="flex flex-col gap-5 xl:sticky xl:top-[calc(var(--header-h)+1.5rem)] xl:self-start">
          <FormField id="guide-category" label="Category">
            <NativeSelect value={draft.category} onChange={(event) => set("category", event.target.value as GuideCategory)}
              {...describedBy("guide-category")}>
              {GUIDE_CATEGORIES.map((category) => <option key={category.value} value={category.value}>{category.label}</option>)}
            </NativeSelect>
          </FormField>
          <StoreImageInput id="guide-cover" label="Cover photo" value={draft.coverUrl}
            requestUpload={guidesAdminApi.requestCover} onChange={(value) => set("coverUrl", value ?? "")} />
          <div className="grid grid-cols-2 gap-3">
            <FormField id="guide-brand" label="Make" error={errors.brandSlug}>
              <Input placeholder="toyota" value={draft.brandSlug} onChange={(event) => set("brandSlug", event.target.value.toLowerCase())}
                {...describedBy("guide-brand", errors.brandSlug)} />
            </FormField>
            <FormField id="guide-model" label="Model" error={errors.modelSlug}>
              <Input placeholder="aqua" value={draft.modelSlug} onChange={(event) => set("modelSlug", event.target.value.toLowerCase())}
                {...describedBy("guide-model", errors.modelSlug)} />
            </FormField>
          </div>
          <p className="-mt-3 text-xs text-muted-foreground">Optional: the article then lists live ads of this make and model.</p>
          <FormField id="guide-byline" label="Byline">
            <Input maxLength={80} value={draft.byline} onChange={(event) => set("byline", event.target.value)} {...describedBy("guide-byline")} />
          </FormField>
          <OptionCard type="checkbox" icon={<StarIcon />} label="Feature this article"
            description="It leads the Reviews & guides page."
            checked={draft.featured} onChange={(event) => set("featured", event.target.checked)} />
        </aside>
      </div>
    </div>
  );
}
