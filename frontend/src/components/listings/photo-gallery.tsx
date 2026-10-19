"use client";

import { CarFrontIcon, ChevronLeftIcon, ChevronRightIcon, ExpandIcon } from "lucide-react";
import Image from "next/image";
import { useRef, useState } from "react";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogTitle } from "@/components/ui/dialog";
import type { Photo } from "@/lib/listings/types";
import { cn } from "@/lib/utils";

/**
 * Main photo with a thumbnail strip; tap to open a viewer that fits the screen, with a counter,
 * arrow keys and swipe.
 */
/** What the gallery shows of a photo: an ad's, or a station's (whose one URL fills all three). */
export type GalleryPhoto = Pick<Photo, "id" | "thumbUrl" | "mediumUrl" | "largeUrl">;

export function PhotoGallery({ photos, title }: { photos: GalleryPhoto[]; title: string }) {
  const [index, setIndex] = useState(0);
  const [open, setOpen] = useState(false);
  const swipe = useRef<number | null>(null);

  if (photos.length === 0) {
    return (
      <div className="flex aspect-[16/10] items-center justify-center rounded-xl bg-night text-night-muted">
        <CarFrontIcon className="size-16" />
      </div>
    );
  }

  const current = photos[index];
  const go = (delta: number) => setIndex((i) => (i + delta + photos.length) % photos.length);

  return (
    <div className="flex flex-col gap-2">
      <button
        type="button"
        onClick={() => setOpen(true)}
        className="group relative aspect-[16/10] overflow-hidden rounded-xl bg-night"
        aria-label="Open photos full screen"
      >
        <Image src={current.largeUrl ?? current.mediumUrl ?? ""} alt={`${title}, photo ${index + 1}`} fill unoptimized preload
          sizes="(min-width: 1024px) 60vw, 100vw" className="object-cover" />
        <span className="caps absolute right-3 bottom-3 flex h-[26px] items-center gap-1.5 rounded-pill bg-night px-2.5 text-night-foreground tabular-nums">
          <ExpandIcon className="size-3.5" /> {index + 1} / {photos.length} photos
        </span>
      </button>

      {photos.length > 1 && (
        <ul className="flex gap-2 overflow-x-auto pb-1" aria-label="Photos">
          {photos.map((photo, i) => (
            <li key={photo.id} className="shrink-0">
              <button
                type="button"
                onClick={() => setIndex(i)}
                aria-current={i === index}
                aria-label={`Show photo ${i + 1}`}
                className={cn("relative block h-16 w-24 overflow-hidden rounded-md border-2", i === index ? "border-brand" : "border-transparent opacity-70 hover:opacity-100")}
              >
                <Image src={photo.thumbUrl ?? ""} alt="" fill unoptimized sizes="96px" className="object-cover" />
              </button>
            </li>
          ))}
        </ul>
      )}

      <Dialog open={open} onOpenChange={setOpen}>
        <DialogContent
          className="night max-w-[min(96vw,1400px)] gap-3 border-0 border-t-0 bg-black p-3 sm:p-4"
          onKeyDown={(event) => {
            if (event.key === "ArrowRight") go(1);
            if (event.key === "ArrowLeft") go(-1);
          }}
          onPointerDown={(event) => {
            swipe.current = event.pointerType === "mouse" ? null : event.clientX;
          }}
          onPointerUp={(event) => {
            const start = swipe.current;
            swipe.current = null;
            if (start == null || photos.length < 2) return;
            const dx = event.clientX - start;
            if (Math.abs(dx) >= 50) go(dx < 0 ? 1 : -1);
          }}
        >
          <DialogTitle className="sr-only">{title}</DialogTitle>
          <DialogDescription className="sr-only">Photo {index + 1} of {photos.length}. Use the arrow keys or swipe for the others.</DialogDescription>
          {/* Fits the window: the photo is never taller than the screen, whatever its shape. */}
          <div className="relative h-[calc(90dvh-6rem)] w-full">
            <Image src={current.largeUrl ?? ""} alt={`${title}, photo ${index + 1}`} fill unoptimized sizes="96vw" className="object-contain" />
          </div>
          <div className="flex items-center justify-between gap-3">
            <p className="font-mono text-xs text-night-subtle tabular-nums" aria-live="polite">
              {String(index + 1).padStart(2, "0")} / {String(photos.length).padStart(2, "0")}
            </p>
            {photos.length > 1 && (
              <div className="flex gap-2">
                <Button variant="onImage" size="icon" onClick={() => go(-1)} aria-label="Previous photo"><ChevronLeftIcon /></Button>
                <Button variant="onImage" size="icon" onClick={() => go(1)} aria-label="Next photo"><ChevronRightIcon /></Button>
              </div>
            )}
          </div>
        </DialogContent>
      </Dialog>
    </div>
  );
}
