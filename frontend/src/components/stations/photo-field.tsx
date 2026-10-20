"use client";

import { ImagePlusIcon, XIcon } from "lucide-react";
import Image from "next/image";
import { useRef, useState } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { errorMessage } from "@/lib/api/problem";
import { uploadFile } from "@/lib/sites/api";
import { stationsApi } from "@/lib/stations/api";
import { cn } from "@/lib/utils";

const TYPES = ["image/jpeg", "image/png", "image/webp"];
const MAX_BYTES = 8 * 1024 * 1024;

/** Uploads one picked file to station media; resolves to its public address. */
async function upload(file: File, onProgress: (fraction: number) => void): Promise<string> {
  if (!TYPES.includes(file.type)) throw new Error("Choose a JPEG, PNG or WebP photo.");
  if (file.size > MAX_BYTES) throw new Error("Photos can be up to 8 MB.");
  const ticket = await stationsApi.upload(file.type, file.size);
  await uploadFile(ticket, file, onProgress);
  return ticket.publicUrl;
}

/**
 * Photos for a station: one (a logo, a cover) or several (the gallery, up to `max`). Each is
 * uploaded as soon as it is picked; removing one only takes it off the station.
 */
export function PhotoField({ label, hint, urls, onChange, max, aspect = "aspect-[4/3]" }: {
  label: string;
  hint?: string;
  urls: string[];
  onChange: (urls: string[]) => void;
  max: number;
  aspect?: string;
}) {
  const input = useRef<HTMLInputElement>(null);
  const [progress, setProgress] = useState<number | null>(null);
  const room = max - urls.length;

  const pick = async (files: FileList | null) => {
    if (!files?.length) return;
    const chosen = Array.from(files).slice(0, max === 1 ? 1 : room);
    const added: string[] = [];
    try {
      for (const [index, file] of chosen.entries()) {
        added.push(await upload(file, (fraction) => setProgress((index + fraction) / chosen.length)));
      }
    } catch (error) {
      toast.error(error instanceof Error && !("status" in error) ? error.message : errorMessage(error));
    } finally {
      setProgress(null);
      if (input.current) input.current.value = "";
    }
    if (added.length) onChange(max === 1 ? added.slice(0, 1) : [...urls, ...added]);
  };

  return (
    <fieldset className="flex flex-col gap-2">
      <legend className="mb-1 text-sm font-medium">{label}</legend>
      {hint && <p className="-mt-1 text-xs text-muted-foreground">{hint}</p>}
      <ul className={cn("grid gap-2", max === 1 ? "grid-cols-1 sm:max-w-xs" : "grid-cols-2 sm:grid-cols-4")}>
        {urls.map((url, index) => (
          <li key={url} className={cn("group relative overflow-hidden border bg-subtle", aspect)}>
            <Image src={url} alt={`${label} ${index + 1}`} fill unoptimized sizes="200px" className="object-cover" />
            <Button variant="onImage" size="icon" className="absolute top-1.5 right-1.5 size-8" aria-label={`Remove ${label.toLowerCase()} ${index + 1}`}
              onClick={() => onChange(urls.filter((other) => other !== url))}>
              <XIcon />
            </Button>
          </li>
        ))}
        {(max === 1 ? urls.length === 0 : room > 0) && (
          <li className={aspect}>
            <button type="button" onClick={() => input.current?.click()} disabled={progress != null}
              className="flex size-full flex-col items-center justify-center gap-1.5 border border-dashed border-border-strong text-sm text-muted-foreground transition-colors hover:border-foreground hover:text-foreground disabled:cursor-wait">
              <ImagePlusIcon className="size-5" />
              {progress != null ? <span className="tabular-nums">Uploading {Math.round(progress * 100)}%</span> : max === 1 ? "Add a photo" : "Add photos"}
            </button>
          </li>
        )}
      </ul>
      {max === 1 && urls.length === 1 && (
        <Button variant="link" className="h-auto w-fit p-0" onClick={() => input.current?.click()} disabled={progress != null}>
          {progress != null ? `Uploading ${Math.round(progress * 100)}%` : "Replace"}
        </Button>
      )}
      <input ref={input} type="file" accept={TYPES.join(",")} multiple={max > 1} className="sr-only" tabIndex={-1}
        aria-label={`Choose ${label.toLowerCase()}`} onChange={(event) => pick(event.target.files)} />
    </fieldset>
  );
}
