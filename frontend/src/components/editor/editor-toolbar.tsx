"use client";

import { useQuery } from "@tanstack/react-query";
import {
  AlertTriangleIcon, ArrowLeftIcon, CheckIcon, CloudIcon, ExternalLinkIcon, HistoryIcon, LayoutTemplateIcon, Loader2Icon,
  MonitorIcon, Redo2Icon, RocketIcon, SmartphoneIcon, TabletIcon, Undo2Icon,
} from "lucide-react";
import Link from "next/link";
import { useState } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Dialog, DialogContent, DialogDescription, DialogTitle } from "@/components/ui/dialog";
import { FormField } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { OptionCard } from "@/components/ui/option-card";
import { QueryState } from "@/components/ui/query-state";
import { RelativeTime } from "@/components/ui/relative-time";
import { SegmentedControl } from "@/components/ui/segmented-control";
import { Skeleton } from "@/components/ui/skeleton";
import { TemplateSwatch } from "@/components/sites/template-swatch";
import { errorMessage } from "@/lib/api/problem";
import { replaceDocument } from "@/lib/sites/commands";
import { siteApi } from "@/lib/sites/api";
import { siteUrl } from "@/lib/tenancy";
import { canPublish, useEditor, type Device } from "./editor-store";
import { saveNow } from "./use-autosave";

const ROOT_DOMAIN = process.env.NEXT_PUBLIC_ROOT_DOMAIN ?? "localhost:3000";
const PROTOCOL = ROOT_DOMAIN.startsWith("localhost") ? "http" : "https";
const DEVICES: { device: Device; label: string; icon: typeof MonitorIcon }[] = [
  { device: "desktop", label: "Desktop", icon: MonitorIcon },
  { device: "tablet", label: "Tablet", icon: TabletIcon },
  { device: "mobile", label: "Phone", icon: SmartphoneIcon },
];

export function EditorToolbar() {
  const store = useEditor((state) => state.store)!;
  const handle = useEditor((state) => state.handle);
  const device = useEditor((state) => state.device);
  const canUndo = useEditor((state) => state.history.past.length > 0);
  const canRedo = useEditor((state) => state.history.future.length > 0);
  const publishedVersion = useEditor((state) => state.publishedVersion);
  const { undo, redo, setDevice } = useEditor.getState();
  const live = siteUrl(handle, ROOT_DOMAIN, PROTOCOL);

  return (
    <header className="night flex flex-wrap items-center gap-2 border-b px-3 py-2">
      <Button variant="ghost" size="sm" asChild>
        <Link href="/seller/store" aria-label="Back to store settings"><ArrowLeftIcon /> <span className="hidden sm:inline">Store</span></Link>
      </Button>
      <div className="flex min-w-0 flex-col">
        <span className="truncate text-sm font-semibold">{store.name}</span>
        <a href={live} target="_blank" rel="noopener noreferrer" className="flex items-center gap-1 truncate text-xs text-muted-foreground hover:text-foreground">
          {live.replace(/^https?:\/\//, "")} {publishedVersion ? <ExternalLinkIcon className="size-3" /> : "(not published yet)"}
        </a>
      </div>

      <div className="mx-auto flex items-center gap-1">
        <Button variant="ghost" size="icon" className="size-8" aria-label="Undo" title="Undo (Ctrl+Z)" disabled={!canUndo} onClick={undo}><Undo2Icon /></Button>
        <Button variant="ghost" size="icon" className="size-8" aria-label="Redo" title="Redo (Ctrl+Shift+Z)" disabled={!canRedo} onClick={redo}><Redo2Icon /></Button>
        <SegmentedControl label="Preview size" value={device} onValueChange={setDevice} className="ml-2 *:px-2"
          segments={DEVICES.map(({ device: value, label, icon: Icon }) => ({ value, icon: <Icon />, label: <span className="sr-only">{label}</span> }))} />
      </div>

      <SaveStatus />
      <TemplatesButton />
      <VersionsButton />
      <PublishButton />
    </header>
  );
}

function SaveStatus() {
  const saveState = useEditor((state) => state.saveState);
  const error = useEditor((state) => state.error);
  if (saveState === "conflict") {
    return (
      <span className="flex items-center gap-1 text-xs text-destructive" role="alert">
        <AlertTriangleIcon className="size-4" /> Changed elsewhere.
        <button type="button" className="underline" onClick={() => window.location.reload()}>Reload</button>
      </span>
    );
  }
  if (saveState === "error") {
    return <span className="flex max-w-64 items-center gap-1 truncate text-xs text-destructive" role="alert" title={error ?? ""}><AlertTriangleIcon className="size-4 shrink-0" /> {error}</span>;
  }
  return (
    <span className="flex items-center gap-1 text-xs text-muted-foreground" aria-live="polite">
      {saveState === "saving" ? <><Loader2Icon className="size-3.5 animate-spin" /> Saving</>
        : saveState === "dirty" ? <><CloudIcon className="size-3.5" /> Unsaved</>
        : <><CheckIcon className="size-3.5" /> Draft saved</>}
    </span>
  );
}

function PublishButton() {
  const role = useEditor((state) => state.role);
  const storeId = useEditor((state) => state.storeId);
  const handle = useEditor((state) => state.handle);
  const [open, setOpen] = useState(false);
  const [note, setNote] = useState("");
  const [busy, setBusy] = useState(false);

  if (!canPublish(role)) {
    return <span className="text-xs text-muted-foreground">A manager publishes your changes</span>;
  }

  const publish = async () => {
    setBusy(true);
    try {
      if (!(await saveNow())) {
        toast.error(useEditor.getState().error ?? "Your latest changes could not be saved");
        return;
      }
      const view = await siteApi.publish(storeId, note.trim() || undefined);
      useEditor.getState().loadDraft(view, false);
      setOpen(false);
      setNote("");
      toast.success(`Version ${view.publishedVersion} is live`, {
        action: { label: "View site", onClick: () => window.open(siteUrl(handle, ROOT_DOMAIN, PROTOCOL), "_blank") },
      });
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <Button size="sm" onClick={() => setOpen(true)}><RocketIcon /> Publish</Button>
      <Dialog open={open} onOpenChange={setOpen}>
        <DialogContent>
          <DialogTitle>Publish your website</DialogTitle>
          <DialogDescription>Visitors see this version straight away. You can roll back to any earlier version later.</DialogDescription>
          <FormField id="publish-note" label="What changed? (optional)">
            <Input id="publish-note" maxLength={140} value={note} placeholder="New summer offers banner" onChange={(event) => setNote(event.target.value)} />
          </FormField>
          <Button onClick={publish} pending={busy}>Publish now</Button>
        </DialogContent>
      </Dialog>
    </>
  );
}

function VersionsButton() {
  const storeId = useEditor((state) => state.storeId);
  const role = useEditor((state) => state.role);
  const [open, setOpen] = useState(false);
  const versions = useQuery({ queryKey: ["editor", "versions", storeId], queryFn: () => siteApi.versions(storeId), enabled: open });

  const restore = async (versionId: string, number: number) => {
    try {
      const view = await siteApi.restore(storeId, versionId);
      useEditor.getState().loadDraft(view, true);
      await versions.refetch();
      toast.success(`Version ${number} is live again (as version ${view.publishedVersion})`);
    } catch (error) {
      toast.error(errorMessage(error));
    }
  };

  return (
    <>
      <Button variant="ghost" size="sm" aria-label="Versions" onClick={() => setOpen(true)}><HistoryIcon /> <span className="hidden lg:inline">Versions</span></Button>
      <Dialog open={open} onOpenChange={setOpen}>
        <DialogContent>
          <DialogTitle>Published versions</DialogTitle>
          <DialogDescription>Restoring publishes an old version again, as a new version. Nothing is lost.</DialogDescription>
          <QueryState query={versions} loading={<Skeleton className="h-32" />}
            isEmpty={(list) => list.length === 0}
            empty={<p className="text-sm text-muted-foreground">Nothing published yet.</p>}>
            {(list) => (
              <ul className="flex max-h-[60dvh] flex-col divide-y overflow-y-auto">
                {list.map((version) => (
                  <li key={version.id} className="flex items-center justify-between gap-3 py-2.5">
                    <div className="min-w-0">
                      <p className="text-sm font-medium">Version {version.number} {version.live && <span className="text-xs text-success">· live</span>}</p>
                      <p className="truncate text-xs text-muted-foreground">
                        <RelativeTime iso={version.publishedAt} />{version.note && ` · ${version.note}`}
                      </p>
                    </div>
                    {!version.live && canPublish(role) && (
                      <ConfirmDialog
                        trigger={<Button variant="outline" size="sm">Restore</Button>}
                        title={`Restore version ${version.number}?`}
                        description="It becomes the live site and your draft. Unpublished changes in the draft are replaced."
                        confirmLabel="Restore"
                        onConfirm={() => restore(version.id, version.number)}
                      />
                    )}
                  </li>
                ))}
              </ul>
            )}
          </QueryState>
        </DialogContent>
      </Dialog>
    </>
  );
}

function TemplatesButton() {
  const storeId = useEditor((state) => state.storeId);
  const [open, setOpen] = useState(false);
  const [chosen, setChosen] = useState<string>();
  const [busy, setBusy] = useState(false);
  const templates = useQuery({ queryKey: ["templates"], queryFn: siteApi.templates, enabled: open, staleTime: Infinity });

  const apply = async () => {
    if (!chosen) return;
    setBusy(true);
    try {
      if (!(await saveNow())) {
        toast.error(useEditor.getState().error ?? "Your latest changes could not be saved");
        return;
      }
      const { document, version, run } = useEditor.getState();
      const view = await siteApi.applyTemplate(storeId, chosen, version);
      // Undoable: undo puts the previous draft back (and autosaves it).
      run(replaceDocument(document!, view.document), view.version);
      setOpen(false);
      setChosen(undefined);
      toast.success("Template applied to your draft. Publish when you are happy.", {
        action: { label: "Undo", onClick: () => useEditor.getState().undo() },
      });
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <Button variant="ghost" size="sm" aria-label="Templates" onClick={() => setOpen(true)}><LayoutTemplateIcon /> <span className="hidden lg:inline">Templates</span></Button>
      <Dialog open={open} onOpenChange={(next) => !busy && setOpen(next)}>
        <DialogContent className="max-w-3xl">
          <DialogTitle>Start from a template</DialogTitle>
          <DialogDescription>Replaces your whole draft, which you can undo. Your live site stays as it is until you publish.</DialogDescription>
          <QueryState query={templates}
            loading={<div className="grid gap-3 sm:grid-cols-3">{[0, 1, 2].map((i) => <Skeleton key={i} className="h-48" />)}</div>}>
            {(list) => (
              <div role="radiogroup" aria-label="Templates" className="-mx-1 grid max-h-[55dvh] gap-3 overflow-y-auto px-1 py-1 sm:grid-cols-3">
                {list.map((template) => (
                  <OptionCard key={template.id} name="editor-template" value={template.id} checked={chosen === template.id}
                    onChange={() => setChosen(template.id)} media={<TemplateSwatch template={template} />}
                    label={template.name} description={template.description} />
                ))}
              </div>
            )}
          </QueryState>
          <div className="flex flex-wrap items-center justify-end gap-2">
            <Button variant="ghost" onClick={() => setOpen(false)} disabled={busy}>Cancel</Button>
            <Button onClick={apply} pending={busy} disabled={!chosen}>Replace my draft</Button>
          </div>
        </DialogContent>
      </Dialog>
    </>
  );
}
