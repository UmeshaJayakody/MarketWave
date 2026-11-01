"use client";

import { useQueryClient } from "@tanstack/react-query";
import { PencilIcon, PlusIcon, Trash2Icon, UsersRoundIcon } from "lucide-react";
import Link from "next/link";
import { useId, useState, type FormEvent } from "react";
import { toast } from "sonner";
import { PhotoField } from "@/components/stations/photo-field";
import { Alert } from "@/components/ui/alert";
import { BackLink } from "@/components/ui/back-link";
import { Button } from "@/components/ui/button";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Dialog, DialogContent, DialogDescription, DialogTitle } from "@/components/ui/dialog";
import { EmptyState } from "@/components/ui/empty-state";
import { FormField, describedBy } from "@/components/ui/form-field";
import { BlockHeading } from "@/components/ui/headings";
import { Input } from "@/components/ui/input";
import { QueryState } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage, isApiError } from "@/lib/api/problem";
import { rentalsApi } from "@/lib/rentals/api";
import { useMyHost } from "@/lib/rentals/hooks";
import { tripsApi } from "@/lib/trips/api";
import { tripKeys, useCrew } from "@/lib/trips/hooks";
import type { Crew, CrewInput, CrewRole } from "@/lib/trips/types";
import { CrewCard } from "./crew-card";

type Editing = { role: CrewRole; member?: Crew };

/** The operator's drivers and conductors: travellers see them on each bus they crew. */
export function CrewPage() {
  const host = useMyHost();
  const crew = useCrew();
  const queryClient = useQueryClient();
  const [editing, setEditing] = useState<Editing | null>(null);
  return (
    <div className="flex flex-col gap-6">
      <BackLink href="/account/rentals">Rent out your vehicles</BackLink>
      <BlockHeading title="Your crew" description="Every bus travels with one of your drivers and one of your conductors. Travellers read about them before they ask."
        actions={host.data ? (
          <div className="flex flex-wrap gap-2">
            <Button variant="outline" onClick={() => setEditing({ role: "CONDUCTOR" })}><PlusIcon /> Add a conductor</Button>
            <Button onClick={() => setEditing({ role: "DRIVER" })}><PlusIcon /> Add a driver</Button>
          </div>
        ) : undefined} />
      <QueryState query={host} loading={<Skeleton className="h-40" />}>
        {(profile) => !profile ? (
          <Alert>Set up your rental profile first. <Link href="/account/rentals" className="font-medium underline">Make it now</Link></Alert>
        ) : (
          <QueryState query={crew} loading={<Skeleton className="h-40" />} isEmpty={(list) => list.length === 0}
            empty={
              <EmptyState icon={<UsersRoundIcon />} title="No crew yet"
                action={<Button onClick={() => setEditing({ role: "DRIVER" })}><PlusIcon /> Add a driver</Button>}>
                Add your drivers (years driving, years on buses, licence, accident-free years) and conductors.
              </EmptyState>
            }>
            {(list) => (
              <ul aria-label="Crew" className="grid gap-4 md:grid-cols-2">
                {list.map((member) => (
                  <li key={member.id} className="flex flex-col gap-2">
                    <CrewCard crew={member} />
                    <div className="flex gap-2">
                      <Button size="sm" variant="outline" onClick={() => setEditing({ role: member.role, member })}><PencilIcon /> Edit</Button>
                      <ConfirmDialog trigger={<Button size="sm" variant="ghost"><Trash2Icon /> Remove</Button>}
                        title={`Remove ${member.name}?`} description="Only someone who isn't a bus's crew can be removed." confirmLabel="Remove" destructive
                        onConfirm={async () => {
                          try {
                            await tripsApi.removeCrew(member.id);
                            await queryClient.invalidateQueries({ queryKey: tripKeys.crew });
                            toast.success(`${member.name} removed`);
                          } catch (error) {
                            toast.error(errorMessage(error));
                          }
                        }} />
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </QueryState>
        )}
      </QueryState>
      <Dialog open={editing != null} onOpenChange={(open) => !open && setEditing(null)}>
        <DialogContent className="max-h-[calc(100dvh-2rem)] max-w-xl overflow-y-auto">
          <DialogTitle>{editing?.member ? `Edit ${editing.member.name}` : editing?.role === "DRIVER" ? "Add a driver" : "Add a conductor"}</DialogTitle>
          <DialogDescription>Travellers see this on every bus they crew.</DialogDescription>
          {editing && <CrewForm key={editing.member?.id ?? editing.role} role={editing.role} member={editing.member} onDone={() => setEditing(null)} />}
        </DialogContent>
      </Dialog>
    </div>
  );
}

function CrewForm({ role, member, onDone }: { role: CrewRole; member?: Crew; onDone: () => void }) {
  const id = useId();
  const queryClient = useQueryClient();
  const driver = role === "DRIVER";
  const [photo, setPhoto] = useState<string[]>(member?.photoUrl ? [member.photoUrl] : []);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState(false);
  const field = (name: string) => `${id}-${name}`;

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const text = (name: string) => String(data.get(name) ?? "").trim();
    const num = (name: string) => (text(name) === "" ? null : Number(text(name)));
    const years = Number(text("yearsExperience"));
    const problems: Record<string, string> = {};
    if (text("name").length < 2) problems.name = "Enter their name";
    if (!(years >= 0 && years <= 60)) problems.yearsExperience = "0 to 60 years";
    if (driver && !(num("busYears") != null && num("busYears")! >= 0 && num("busYears")! <= years)) problems.busYears = "How many of those years were on buses";
    if (driver && !text("licenceClass")) problems.licenceClass = "Their licence class, like D1";
    if (text("languages").length < 2) problems.languages = "The languages they speak";
    setErrors(problems);
    if (Object.keys(problems).length > 0) return;
    const input: CrewInput = {
      role, name: text("name"), photoUrl: photo[0] ?? null, yearsExperience: years, busYears: driver ? num("busYears") : null,
      licenceClass: driver ? text("licenceClass") : null, accidentFreeYears: driver ? num("accidentFreeYears") : null,
      firstAidTrained: data.get("firstAid") === "on", languages: text("languages"), regions: text("regions") || undefined,
      about: text("about") || undefined,
    };
    setBusy(true);
    try {
      if (member) await tripsApi.updateCrew(member.id, input);
      else await tripsApi.addCrew(input);
      await queryClient.invalidateQueries({ queryKey: tripKeys.crew });
      toast.success(member ? "Saved" : `${input.name} added`);
      onDone();
    } catch (failure) {
      toast.error(isApiError(failure) && Array.isArray(failure.problem.violations)
        ? (failure.problem.violations as string[]).join("; ") : errorMessage(failure));
    } finally {
      setBusy(false);
    }
  };

  return (
    <form onSubmit={submit} noValidate className="flex flex-col gap-4">
      <FormField id={field("name")} label="Name" error={errors.name}>
        <Input {...describedBy(field("name"), errors.name)} name="name" defaultValue={member?.name} maxLength={80} />
      </FormField>
      <PhotoField label="Photo (optional)" hint="A clear face photo helps travellers trust the crew." urls={photo} onChange={setPhoto} max={1}
        aspect="aspect-square" requestUpload={rentalsApi.upload} />
      <div className="grid gap-4 sm:grid-cols-3">
        <FormField id={field("yearsExperience")} label={driver ? "Years driving" : "Years as a conductor"} error={errors.yearsExperience}>
          <Input {...describedBy(field("yearsExperience"), errors.yearsExperience)} name="yearsExperience" type="number" min={0} max={60}
            defaultValue={member?.yearsExperience ?? ""} />
        </FormField>
        {driver && (
          <>
            <FormField id={field("busYears")} label="Of those, on buses" error={errors.busYears}>
              <Input {...describedBy(field("busYears"), errors.busYears)} name="busYears" type="number" min={0} max={60} defaultValue={member?.busYears ?? ""} />
            </FormField>
            <FormField id={field("licenceClass")} label="Licence class" error={errors.licenceClass}>
              <Input {...describedBy(field("licenceClass"), errors.licenceClass)} name="licenceClass" maxLength={20} defaultValue={member?.licenceClass ?? ""} placeholder="D1" />
            </FormField>
            <FormField id={field("accidentFreeYears")} label="Accident-free years (optional)">
              <Input id={field("accidentFreeYears")} name="accidentFreeYears" type="number" min={0} max={60} defaultValue={member?.accidentFreeYears ?? ""} />
            </FormField>
          </>
        )}
      </div>
      <FormField id={field("languages")} label="Languages" error={errors.languages}>
        <Input {...describedBy(field("languages"), errors.languages)} name="languages" maxLength={100} defaultValue={member?.languages ?? "Sinhala, English"} />
      </FormField>
      <FormField id={field("regions")} label="Roads they know well (optional)">
        <Input id={field("regions")} name="regions" maxLength={300} defaultValue={member?.regions ?? ""} placeholder="Hill country, the south coast" />
      </FormField>
      <label className="flex items-center gap-2.5 text-sm font-medium">
        <input type="checkbox" name="firstAid" className="size-4 accent-primary" defaultChecked={member?.firstAidTrained ?? false} />
        First aid trained
      </label>
      <FormField id={field("about")} label="About them (optional)">
        <Textarea id={field("about")} name="about" rows={3} maxLength={1000} defaultValue={member?.about ?? ""} />
      </FormField>
      <div className="flex justify-end gap-2">
        <Button variant="ghost" onClick={onDone}>Cancel</Button>
        <Button type="submit" pending={busy}>{member ? "Save" : "Add"}</Button>
      </div>
    </form>
  );
}
