"use client";

import {
  closestCenter,
  DndContext,
  KeyboardSensor,
  PointerSensor,
  useSensor,
  useSensors,
  type DragEndEvent,
} from "@dnd-kit/core";
import { arrayMove, rectSortingStrategy, SortableContext, sortableKeyboardCoordinates, useSortable } from "@dnd-kit/sortable";
import { CSS } from "@dnd-kit/utilities";
import { AlertTriangleIcon, GripVerticalIcon, ImagePlusIcon, Loader2Icon, Trash2Icon } from "lucide-react";
import Image from "next/image";
import { useEffect, useId, useRef, useState, type DragEvent } from "react";
import { toast } from "sonner";
import { Badge } from "@/components/ui/badge";
import { NativeSelect } from "@/components/ui/native-select";
import { errorMessage } from "@/lib/api/problem";
import { ACCEPTED_TYPES, MAX_PHOTOS, nextView, rejectFile } from "@/lib/listings/ad-form";
import { listingsApi, uploadToStorage } from "@/lib/listings/api";
import { useTaxonomy } from "@/lib/listings/hooks";
import type { OwnerAd, Photo, PhotoViewName } from "@/lib/listings/types";
import { cn } from "@/lib/utils";

interface Upload {
  key: string;
  name: string;
  preview: string;
  progress: number;
  photoId?: string;
  error?: string;
}

const PARALLEL_UPLOADS = 3;

/** Runs the tasks with at most `limit` in flight. */
async function runPool(tasks: (() => Promise<void>)[], limit: number) {
  const queue = [...tasks];
  await Promise.all(Array.from({ length: Math.min(limit, queue.length) }, async () => {
    while (queue.length > 0) await queue.shift()!();
  }));
}

/**
 * Photos go straight from the browser to object storage with presigned URLs, so large
 * files never pass through our servers. Each upload: ask the API for a URL, PUT the file
 * (with progress), confirm, then the server makes the thumbnails in the background.
 * The first photo is the cover; drag to reorder.
 */
export function PhotoUploader({ ad, onChanged }: { ad: OwnerAd; onChanged: () => Promise<unknown> }) {
  const [uploads, setUploads] = useState<Upload[]>([]);
  const [previews, setPreviews] = useState<Record<string, string>>({});
  const [order, setOrder] = useState<string[] | null>(null);
  const [dragOver, setDragOver] = useState(false);
  const inputRef = useRef<HTMLInputElement>(null);
  const dndId = useId();
  const { data: taxonomy } = useTaxonomy();

  const sensors = useSensors(
    useSensor(PointerSensor, { activationConstraint: { distance: 6 } }),
    useSensor(KeyboardSensor, { coordinateGetter: sortableKeyboardCoordinates }),
  );

  // Object URLs hold the file in memory until revoked.
  const allPreviews = useRef<string[]>([]);
  useEffect(() => () => allPreviews.current.forEach((url) => URL.revokeObjectURL(url)), []);

  const inFlight = new Set(uploads.map((upload) => upload.photoId).filter(Boolean));
  const serverPhotos = [...ad.photos].sort((a, b) => a.sortOrder - b.sortOrder).filter((photo) => !inFlight.has(photo.id));
  const photos = order ? order.map((id) => serverPhotos.find((photo) => photo.id === id)).filter((photo): photo is Photo => Boolean(photo)) : serverPhotos;
  const uploading = uploads.some((upload) => !upload.error);
  const room = MAX_PHOTOS - ad.photos.length - uploads.filter((upload) => !upload.error && !upload.photoId).length;

  const patch = (key: string, change: Partial<Upload>) =>
    setUploads((current) => current.map((upload) => (upload.key === key ? { ...upload, ...change } : upload)));

  const uploadOne = async (file: File, view: PhotoViewName, key: string, preview: string) => {
    let photoId: string | undefined;
    try {
      const ticket = await listingsApi.requestUpload(ad.id, view, file.type, file.size);
      photoId = ticket.photo.id;
      patch(key, { photoId });
      await uploadToStorage(ticket, file, (progress) => patch(key, { progress }));
      setPreviews((current) => ({ ...current, [ticket.photo.id]: preview }));
      await listingsApi.completeUpload(ad.id, ticket.photo.id);
      await onChanged();
      setUploads((current) => current.filter((upload) => upload.key !== key));
    } catch (error) {
      patch(key, { error: errorMessage(error) });
      // Free the slot the unfinished photo would otherwise hold.
      if (photoId) await listingsApi.deletePhoto(ad.id, photoId).catch(() => undefined);
    }
  };

  const addFiles = (files: File[]) => {
    let accepted = files.filter((file) => {
      const reason = rejectFile(file);
      if (reason) toast.error(`${file.name}: ${reason}`);
      return !reason;
    });
    if (accepted.length > room) {
      toast.error(room > 0 ? `You can add ${room} more photo${room === 1 ? "" : "s"}` : `An ad can have up to ${MAX_PHOTOS} photos`);
      accepted = accepted.slice(0, Math.max(0, room));
    }
    if (accepted.length === 0) return;

    const taken = ad.photos.map((photo) => photo.view);
    const batch = accepted.map((file) => {
      const view = nextView(taken);
      taken.push(view);
      const preview = URL.createObjectURL(file);
      allPreviews.current.push(preview);
      return { key: crypto.randomUUID(), file, view, preview };
    });
    setUploads((current) => [...current, ...batch.map(({ key, file, preview }) => ({ key, name: file.name, preview, progress: 0 }))]);
    void runPool(batch.map(({ file, view, key, preview }) => () => uploadOne(file, view, key, preview)), PARALLEL_UPLOADS);
  };

  const onDrop = (event: DragEvent) => {
    event.preventDefault();
    setDragOver(false);
    addFiles(Array.from(event.dataTransfer.files));
  };

  const onDragEnd = async ({ active, over }: DragEndEvent) => {
    if (!over || active.id === over.id) return;
    const ids = photos.map((photo) => photo.id);
    const next = arrayMove(ids, ids.indexOf(String(active.id)), ids.indexOf(String(over.id)));
    setOrder(next);
    try {
      await listingsApi.reorderPhotos(ad.id, next);
      await onChanged();
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setOrder(null);
    }
  };

  // What each photo is busy with, so its controls show progress and can't be used twice.
  const [busy, setBusy] = useState<Record<string, "view" | "delete">>({});
  const working = async (photo: Photo, what: "view" | "delete", action: () => Promise<unknown>) => {
    setBusy((current) => ({ ...current, [photo.id]: what }));
    try {
      await action();
      await onChanged();
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusy((current) => Object.fromEntries(Object.entries(current).filter(([id]) => id !== photo.id)));
    }
  };

  const changeView = (photo: Photo, view: PhotoViewName) =>
    working(photo, "view", () => listingsApi.changePhotoView(ad.id, photo.id, view));

  const remove = (photo: Photo) => working(photo, "delete", () => listingsApi.deletePhoto(ad.id, photo.id));

  return (
    <div className="flex flex-col gap-4">
      <div
        onDragOver={(event) => {
          event.preventDefault();
          setDragOver(true);
        }}
        onDragLeave={() => setDragOver(false)}
        onDrop={onDrop}
        className={cn(
          "flex flex-col items-center gap-3 rounded-xl border-2 border-dashed px-6 py-10 text-center transition",
          dragOver ? "border-primary bg-primary/5" : "border-border",
        )}
      >
        <ImagePlusIcon className="size-10 text-muted-foreground" />
        <div>
          <p className="font-medium">Drag photos here, or</p>
          <button type="button" onClick={() => inputRef.current?.click()} className="font-medium text-primary underline-offset-4 hover:underline" disabled={room <= 0}>
            choose from your device
          </button>
        </div>
        <p className="text-xs text-muted-foreground">
          JPEG, PNG or WebP up to 10 MB. {ad.photos.length} of {MAX_PHOTOS} photos. Clear photos from every side sell faster.
        </p>
        <input
          ref={inputRef}
          type="file"
          accept={ACCEPTED_TYPES.join(",")}
          multiple
          className="sr-only"
          aria-label="Choose photos"
          onChange={(event) => {
            addFiles(Array.from(event.target.files ?? []));
            event.target.value = "";
          }}
        />
      </div>

      {(photos.length > 0 || uploads.length > 0) && (
        <>
          {photos.length > 1 && (
            <p className="text-sm text-muted-foreground">
              The first photo is the cover. {uploading ? "You can reorder once uploads finish." : "Drag the handle to reorder."}
            </p>
          )}
          <DndContext id={dndId} sensors={sensors} collisionDetection={closestCenter} onDragEnd={onDragEnd}>
            <SortableContext items={photos.map((photo) => photo.id)} strategy={rectSortingStrategy} disabled={uploading}>
              <ul className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-4" aria-label="Photos">
                {photos.map((photo, index) => (
                  <SortablePhoto
                    key={photo.id}
                    photo={photo}
                    cover={index === 0}
                    locked={uploading}
                    preview={previews[photo.id]}
                    views={taxonomy?.photoViews ?? []}
                    busy={busy[photo.id]}
                    onView={(view) => changeView(photo, view)}
                    onRemove={() => remove(photo)}
                  />
                ))}
                {uploads.map((upload) => (
                  <li key={upload.key} className="relative overflow-hidden rounded-lg border bg-muted">
                    <div className="relative aspect-[4/3]">
                      <Image src={upload.preview} alt="" fill unoptimized className={cn("object-cover", !upload.error && "opacity-60")} />
                    </div>
                    <div className="flex flex-col gap-1.5 p-2 text-xs">
                      <p className="truncate font-medium">{upload.name}</p>
                      {upload.error ? (
                        <div className="flex items-center justify-between gap-2 text-destructive">
                          <span className="flex items-center gap-1"><AlertTriangleIcon className="size-3.5" /> {upload.error}</span>
                          <button type="button" className="underline" onClick={() => setUploads((current) => current.filter((u) => u.key !== upload.key))}>
                            Dismiss
                          </button>
                        </div>
                      ) : (
                        <div className="h-1.5 overflow-hidden rounded-pill bg-background" role="progressbar" aria-label={`Uploading ${upload.name}`}
                          aria-valuemin={0} aria-valuemax={100} aria-valuenow={Math.round(upload.progress * 100)}>
                          <div className="h-full bg-primary transition-[width]" style={{ width: `${Math.round(upload.progress * 100)}%` }} />
                        </div>
                      )}
                    </div>
                  </li>
                ))}
              </ul>
            </SortableContext>
          </DndContext>
        </>
      )}
    </div>
  );
}

function SortablePhoto({
  photo,
  cover,
  locked,
  preview,
  views,
  busy,
  onView,
  onRemove,
}: {
  photo: Photo;
  cover: boolean;
  locked: boolean;
  preview?: string;
  views: { value: string; label: string }[];
  busy?: "view" | "delete";
  onView: (view: PhotoViewName) => void;
  onRemove: () => void;
}) {
  const { attributes, listeners, setNodeRef, setActivatorNodeRef, transform, transition, isDragging } = useSortable({ id: photo.id, disabled: locked });
  const src = photo.status === "READY" ? photo.thumbUrl : preview;

  return (
    <li
      ref={setNodeRef}
      style={{ transform: CSS.Transform.toString(transform), transition }}
      className={cn("relative overflow-hidden rounded-lg border bg-card", isDragging && "z-10 shadow-lg ring-2 ring-primary")}
    >
      <div className="relative aspect-[4/3] bg-muted">
        {src && <Image src={src} alt={`Photo: ${photo.view.toLowerCase().replaceAll("_", " ")}`} fill unoptimized sizes="25vw" className="object-cover" />}
        {photo.status === "PROCESSING" && (
          <span className="absolute inset-0 flex items-center justify-center gap-1.5 bg-background/50 text-xs font-medium">
            <Loader2Icon className="size-4 animate-spin" /> Processing
          </span>
        )}
        {(photo.status === "FAILED" || photo.status === "PENDING_UPLOAD") && (
          <span className="absolute inset-0 flex items-center justify-center gap-1.5 bg-background/80 p-2 text-center text-xs font-medium text-destructive">
            <AlertTriangleIcon className="size-4 shrink-0" />
            {photo.status === "FAILED" ? "Couldn't process this photo" : "Upload didn't finish"}
          </span>
        )}
        {cover && photo.status === "READY" && <Badge className="absolute top-2 left-2">Cover</Badge>}
        <button
          ref={setActivatorNodeRef}
          type="button"
          {...attributes}
          {...listeners}
          aria-label="Drag to reorder"
          disabled={locked}
          className="absolute top-2 right-2 cursor-grab rounded-md bg-background/90 p-1 shadow-sm active:cursor-grabbing disabled:cursor-not-allowed disabled:opacity-50"
        >
          <GripVerticalIcon className="size-4" />
        </button>
      </div>
      <div className="flex items-center gap-1.5 p-2" aria-busy={busy ? true : undefined}>
        <NativeSelect
          aria-label="What this photo shows"
          value={photo.view}
          disabled={Boolean(busy)}
          onChange={(event) => onView(event.target.value as PhotoViewName)}
          className="h-8 text-xs"
        >
          {views.map((view) => <option key={view.value} value={view.value}>{view.label}</option>)}
        </NativeSelect>
        <button type="button" onClick={onRemove} aria-label="Delete photo" disabled={Boolean(busy)}
          className="rounded-md p-1.5 text-muted-foreground hover:bg-destructive/10 hover:text-destructive disabled:opacity-60">
          {busy === "delete" ? <Loader2Icon className="size-4 motion-safe:animate-spin" /> : <Trash2Icon className="size-4" />}
        </button>
      </div>
      {busy === "view" && (
        <span className="absolute inset-x-0 top-0 flex h-[calc(100%-3rem)] items-center justify-center bg-background/40 text-xs font-medium">
          <Loader2Icon className="mr-1.5 size-4 motion-safe:animate-spin" /> Saving
        </span>
      )}
    </li>
  );
}
