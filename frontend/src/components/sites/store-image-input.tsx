"use client";

import { ImagePlusIcon, Loader2Icon, XIcon } from "lucide-react";
import Image from "next/image";
import { useRef, useState } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { errorMessage } from "@/lib/api/problem";
import { storesApi, uploadFile } from "@/lib/sites/api";
import type { UploadTicket } from "@/lib/sites/types";
import { cn } from "@/lib/utils";

const IMAGE_TYPES = ["image/jpeg", "image/png", "image/webp"];
const MAX_IMAGE_BYTES = 8 * 1024 * 1024;

/**
 * An image: upload straight to storage (presigned URL) or paste an address. Uploads go to the
 * store's media (storeId), or wherever `requestUpload` asks (a Reviews & guides cover).
 */
export function StoreImageInput({
  id,
  storeId,
  requestUpload,
  label,
  value,
  onChange,
  aspect = "aspect-[16/9]",
}: {
  id: string;
  storeId?: string;
  requestUpload?: (contentType: string, sizeBytes: number) => Promise<UploadTicket>;
  label: string;
  value: string;
  onChange: (value: string | undefined) => void;
  aspect?: string;
}) {
  const input = useRef<HTMLInputElement>(null);
  const [uploading, setUploading] = useState(false);

  const upload = async (file: File) => {
    if (!IMAGE_TYPES.includes(file.type)) return toast.error("Use a JPEG, PNG or WebP image");
    if (file.size > MAX_IMAGE_BYTES) return toast.error("Images must be 8 MB or smaller");
    setUploading(true);
    try {
      const ticket = requestUpload
        ? await requestUpload(file.type, file.size)
        : await storesApi.requestUpload(storeId!, file.type, file.size);
      await uploadFile(ticket, file);
      onChange(ticket.publicUrl);
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setUploading(false);
    }
  };

  return (
    <div className="flex flex-col gap-1.5">
      <Label htmlFor={id}>{label}</Label>
      {value && (
        <div className={cn("relative overflow-hidden rounded-md border bg-muted", aspect)}>
          <Image src={value} alt="" fill unoptimized sizes="320px" className="object-cover" />
          <button type="button" aria-label={`Remove ${label.toLowerCase()}`} onClick={() => onChange(undefined)}
            className="absolute top-1 right-1 rounded-pill bg-background/90 p-1 shadow"><XIcon className="size-3.5" /></button>
        </div>
      )}
      <div className="flex gap-2">
        <Input id={id} placeholder="https://..." value={value} onChange={(event) => onChange(event.target.value.trim() || undefined)} />
        <Button type="button" variant="outline" size="icon" className="shrink-0" aria-label={`Upload ${label.toLowerCase()}`}
          disabled={uploading} onClick={() => input.current?.click()}>
          {uploading ? <Loader2Icon className="animate-spin" /> : <ImagePlusIcon />}
        </Button>
      </div>
      <input ref={input} type="file" accept={IMAGE_TYPES.join(",")} className="sr-only" tabIndex={-1} aria-hidden
        onChange={(event) => {
          const file = event.target.files?.[0];
          if (file) void upload(file);
          event.target.value = "";
        }} />
    </div>
  );
}
