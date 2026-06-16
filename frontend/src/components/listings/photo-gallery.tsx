"use client";

import { CarFrontIcon, ChevronLeftIcon, ChevronRightIcon, ExpandIcon } from "lucide-react";
import Image from "next/image";
import { useState } from "react";
import { Dialog, DialogContent, DialogTitle } from "@/components/ui/dialog";
import type { Photo } from "@/lib/listings/types";
import { cn } from "@/lib/utils";

/** Main photo with a thumbnail strip; tap to open a full-screen viewer with keyboard navigation. */
export function PhotoGallery({ photos, title }: { photos: Photo[]; title: string }) {
  const [index, setIndex] = useState(0);
  const [open, setOpen] = useState(false);

  if (photos.length === 0) {
    return (
      <div className="flex aspect-[4/3] items-center justify-center rounded-xl bg-muted text-muted-foreground">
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
        className="group relative aspect-[4/3] overflow-hidden rounded-xl bg-muted"
        aria-label="Open photos full screen"
      >
        <Image src={current.largeUrl ?? current.mediumUrl ?? ""} alt={`${title}, photo ${index + 1}`} fill unoptimized priority
          sizes="(min-width: 1024px) 60vw, 100vw" className="object-cover" />
        <span className="absolute right-3 bottom-3 flex items-center gap-1 rounded-full bg-black/60 px-2.5 py-1 text-xs text-white">
          <ExpandIcon className="size-3.5" /> {index + 1} / {photos.length}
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
                className={cn("relative block h-16 w-24 overflow-hidden rounded-md border-2", i === index ? "border-primary" : "border-transparent opacity-80 hover:opacity-100")}
              >
                <Image src={photo.thumbUrl ?? ""} alt="" fill unoptimized sizes="96px" className="object-cover" />
              </button>
            </li>
          ))}
        </ul>
      )}

      <Dialog open={open} onOpenChange={setOpen}>
        <DialogContent
          className="max-w-6xl border-0 bg-black p-0 text-white"
          onKeyDown={(event) => {
            if (event.key === "ArrowRight") go(1);
            if (event.key === "ArrowLeft") go(-1);
          }}
        >
          <DialogTitle className="sr-only">{title}</DialogTitle>
          <div className="relative aspect-[4/3] w-full">
            <Image src={current.largeUrl ?? ""} alt={`${title}, photo ${index + 1}`} fill unoptimized sizes="100vw" className="object-contain" />
          </div>
          {photos.length > 1 && (
            <>
              <button type="button" onClick={() => go(-1)} aria-label="Previous photo"
                className="absolute top-1/2 left-2 -translate-y-1/2 rounded-full bg-white/15 p-2 hover:bg-white/25">
                <ChevronLeftIcon />
              </button>
              <button type="button" onClick={() => go(1)} aria-label="Next photo"
                className="absolute top-1/2 right-2 -translate-y-1/2 rounded-full bg-white/15 p-2 hover:bg-white/25">
                <ChevronRightIcon />
              </button>
            </>
          )}
        </DialogContent>
      </Dialog>
    </div>
  );
}
