import { BriefcaseMedicalIcon, LanguagesIcon, MapIcon, ShieldCheckIcon, UserRoundIcon } from "lucide-react";
import Image from "next/image";
import type { ReactNode } from "react";
import type { Crew } from "@/lib/trips/types";

const years = (count: number) => `${count} ${count === 1 ? "year" : "years"}`;

function Fact({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="flex flex-col gap-0.5">
      <dt className="caps text-[0.62rem] text-muted-foreground">{label}</dt>
      <dd className="font-semibold tabular-nums">{children}</dd>
    </div>
  );
}

/**
 * A driver or conductor as travellers see them: who they are, how long they've done this, their
 * licence and safety record (drivers), first aid, languages and the roads they know.
 */
export function CrewCard({ crew }: { crew: Crew }) {
  const driver = crew.role === "DRIVER";
  return (
    <article className="flex flex-col gap-4 border bg-card p-5">
      <header className="flex items-center gap-4">
        {crew.photoUrl ? (
          <Image src={crew.photoUrl} alt="" width={64} height={64} unoptimized className="size-16 shrink-0 border bg-subtle object-cover" />
        ) : (
          <span className="grid size-16 shrink-0 place-items-center border bg-subtle text-muted-foreground"><UserRoundIcon className="size-7" /></span>
        )}
        <div className="min-w-0">
          <p className="eyebrow">{driver ? "Driver" : "Conductor"}</p>
          <h3 className="text-lg font-bold tracking-tight">{crew.name}</h3>
        </div>
      </header>
      <dl className="grid grid-cols-2 gap-x-4 gap-y-3 text-sm sm:grid-cols-3">
        <Fact label={driver ? "Driving" : "Experience"}>{years(crew.yearsExperience)}</Fact>
        {driver && crew.busYears != null && <Fact label="On buses">{years(crew.busYears)}</Fact>}
        {driver && crew.licenceClass && <Fact label="Licence">{crew.licenceClass}</Fact>}
        {driver && crew.accidentFreeYears != null && <Fact label="Accident-free">{years(crew.accidentFreeYears)}</Fact>}
      </dl>
      <ul className="flex flex-col gap-1.5 text-sm">
        <li className="flex items-start gap-2"><LanguagesIcon aria-hidden className="mt-0.5 size-4 shrink-0 text-muted-foreground" /> {crew.languages}</li>
        {crew.regions && <li className="flex items-start gap-2"><MapIcon aria-hidden className="mt-0.5 size-4 shrink-0 text-muted-foreground" /> Roads they know: {crew.regions}</li>}
        {crew.firstAidTrained && (
          <li className="flex items-start gap-2"><BriefcaseMedicalIcon aria-hidden className="mt-0.5 size-4 shrink-0 text-success" /> First aid trained</li>
        )}
        {driver && crew.accidentFreeYears != null && crew.accidentFreeYears >= 5 && (
          <li className="flex items-start gap-2"><ShieldCheckIcon aria-hidden className="mt-0.5 size-4 shrink-0 text-success" /> No accidents in {years(crew.accidentFreeYears)}</li>
        )}
      </ul>
      {crew.about && <p className="text-sm whitespace-pre-line text-pretty text-muted-foreground">{crew.about}</p>}
    </article>
  );
}
