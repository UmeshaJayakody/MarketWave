"use client";

import { ArrowDownIcon, ArrowUpIcon, PlusIcon, Trash2Icon } from "lucide-react";
import { useId } from "react";
import type { FieldDef } from "@/blocks/types";
import { StoreImageInput } from "@/components/sites/store-image-input";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { NativeSelect } from "@/components/ui/native-select";
import { Textarea } from "@/components/ui/textarea";
import type { Props } from "@/lib/sites/types";
import { cn } from "@/lib/utils";
import { useEditor } from "./editor-store";

/** A form for a block's props (or one item of a list), generated from its field definitions. */
export function PropsForm({ fields, props, onChange }: { fields: FieldDef[]; props: Props; onChange: (props: Props) => void }) {
  return (
    <div className="flex flex-col gap-4">
      {fields.map((field) => (
        <FieldInput
          key={field.name}
          field={field}
          value={props[field.name]}
          onChange={(value) => {
            const next = { ...props };
            if (value === undefined || value === "") delete next[field.name];
            else next[field.name] = value;
            onChange(next);
          }}
        />
      ))}
    </div>
  );
}

function FieldInput({ field, value, onChange }: { field: FieldDef; value: unknown; onChange: (value: unknown) => void }) {
  const id = useId();
  const pages = useEditor((state) => state.document?.pages ?? []);

  switch (field.kind) {
    case "text": {
      const text = typeof value === "string" ? value : "";
      return (
        <div className="flex flex-col gap-1.5">
          <Label htmlFor={id}>{field.label}{field.required && <span className="text-destructive"> *</span>}</Label>
          {field.multiline ? (
            <Textarea id={id} rows={field.max > 300 ? 6 : 3} maxLength={field.max} value={text} onChange={(event) => onChange(event.target.value)} />
          ) : (
            <Input id={id} maxLength={field.max} value={text} onChange={(event) => onChange(event.target.value)} />
          )}
          <p className="flex justify-between text-xs text-muted-foreground">
            <span>{field.help}</span>
            {text.length > field.max * 0.8 && <span>{text.length}/{field.max}</span>}
          </p>
        </div>
      );
    }
    case "link":
      return (
        <div className="flex flex-col gap-1.5">
          <Label htmlFor={id}>{field.label}</Label>
          <Input id={id} list={`${id}-pages`} placeholder="/stock or https://..." value={typeof value === "string" ? value : ""}
            onChange={(event) => onChange(event.target.value.trim())} />
          <datalist id={`${id}-pages`}>
            {pages.map((page) => <option key={page.slug} value={`/${page.slug}`}>{page.title}</option>)}
          </datalist>
          {field.help && <p className="text-xs text-muted-foreground">{field.help}</p>}
        </div>
      );
    case "image":
      return <ImageField id={id} label={field.label} value={typeof value === "string" ? value : ""} onChange={onChange} />;
    case "choice":
      return (
        <fieldset className="flex flex-col gap-1.5">
          <legend className="caps mb-2 text-muted-foreground">{field.label}</legend>
          {field.options.length <= 3 ? (
            <div className="flex rounded-md border p-0.5">
              {field.options.map((option) => (
                <button key={option.value} type="button" aria-pressed={value === option.value} onClick={() => onChange(option.value)}
                  className={cn("flex-1 rounded px-2 py-1 text-sm", value === option.value ? "bg-primary text-primary-foreground" : "hover:bg-muted")}>
                  {option.label}
                </button>
              ))}
            </div>
          ) : (
            <NativeSelect aria-label={field.label} value={typeof value === "string" ? value : ""} onChange={(event) => onChange(event.target.value)}>
              {field.options.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
            </NativeSelect>
          )}
        </fieldset>
      );
    case "number":
      return (
        <div className="flex flex-col gap-1.5">
          <Label htmlFor={id}>{field.label}</Label>
          <div className="flex items-center gap-2">
            <Input id={id} type="number" min={field.min} max={field.max} step={field.step ?? 1} className="w-28"
              value={typeof value === "number" ? value : ""}
              onChange={(event) => {
                if (event.target.value === "") return onChange(undefined);
                const number = Number(event.target.value);
                onChange(Math.min(field.max, Math.max(field.min, number)));
              }} />
            {field.suffix && <span className="text-sm text-muted-foreground">{field.suffix}</span>}
          </div>
        </div>
      );
    case "boolean":
      return (
        <label className="flex items-center gap-2 text-sm">
          <input type="checkbox" className="size-4 accent-primary" checked={value === true} onChange={(event) => onChange(event.target.checked)} />
          {field.label}
        </label>
      );
    case "items":
      return <ItemsField field={field} value={Array.isArray(value) ? (value as Props[]) : []} onChange={onChange} />;
  }
}

function ItemsField({ field, value, onChange }: { field: Extract<FieldDef, { kind: "items" }>; value: Props[]; onChange: (value: Props[]) => void }) {
  const move = (from: number, to: number) => {
    const next = [...value];
    const [item] = next.splice(from, 1);
    next.splice(to, 0, item);
    onChange(next);
  };
  return (
    <fieldset className="flex flex-col gap-2">
      <legend className="caps mb-2 text-muted-foreground">{field.label}</legend>
      {value.map((item, index) => (
        <div key={index} className="flex flex-col gap-3 rounded-lg border bg-muted/30 p-3">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold text-muted-foreground">{field.itemLabel} {index + 1}</span>
            <div className="flex gap-0.5">
              <IconButton label="Move up" disabled={index === 0} onClick={() => move(index, index - 1)}><ArrowUpIcon /></IconButton>
              <IconButton label="Move down" disabled={index === value.length - 1} onClick={() => move(index, index + 1)}><ArrowDownIcon /></IconButton>
              <IconButton label={`Remove ${field.itemLabel.toLowerCase()}`} onClick={() => onChange(value.filter((_, i) => i !== index))}><Trash2Icon /></IconButton>
            </div>
          </div>
          <PropsForm fields={field.fields} props={item} onChange={(next) => onChange(value.map((entry, i) => (i === index ? next : entry)))} />
        </div>
      ))}
      <Button type="button" variant="outline" size="sm" disabled={value.length >= field.max} onClick={() => onChange([...value, {}])}>
        <PlusIcon /> Add {field.itemLabel.toLowerCase()}
      </Button>
    </fieldset>
  );
}

function IconButton({ label, disabled, onClick, children }: { label: string; disabled?: boolean; onClick: () => void; children: React.ReactNode }) {
  return (
    <button type="button" aria-label={label} title={label} disabled={disabled} onClick={onClick}
      className="rounded p-1 text-muted-foreground hover:bg-background hover:text-foreground disabled:opacity-30 [&_svg]:size-3.5">
      {children}
    </button>
  );
}

/** Image fields upload into the store being edited. */
function ImageField({ id, label, value, onChange }: { id: string; label: string; value: string; onChange: (value: string | undefined) => void }) {
  const storeId = useEditor((state) => state.storeId);
  return <StoreImageInput id={id} storeId={storeId} label={label} value={value} onChange={onChange} />;
}
