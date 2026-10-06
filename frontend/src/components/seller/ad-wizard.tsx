"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { CheckIcon, ExternalLinkIcon, SparklesIcon } from "lucide-react";
import Link from "next/link";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { useState } from "react";
import { useForm, useWatch, type FieldErrors } from "react-hook-form";
import { toast } from "sonner";
import { Alert } from "@/components/ui/alert";
import { Price } from "@/components/ui/price";
import { AdStatusBadge } from "@/components/ui/status-badge";
import { Button } from "@/components/ui/button";
import { Card, CardDescription, CardTitle } from "@/components/ui/card";
import { describedBy, FormField } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import { OptionCard } from "@/components/ui/option-card";
import { QueryState } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import { SlotNotice } from "@/components/billing/slot-notice";
import { useUnsavedChangesGuard } from "@/lib/use-unsaved-changes-guard";
import { errorMessage, isApiError } from "@/lib/api/problem";
import { useAuthStore } from "@/lib/auth/store";
import { COUNTRIES } from "@/lib/auth/types";
import { applyServerErrors } from "@/lib/forms";
import { refreshAdPages } from "@/lib/listings/actions";
import { ORIGIN_OPTIONS } from "@/lib/preorders/format";
import {
  AD_FIELDS, adSchema, adToValues, CURRENCY_BY_COUNTRY, emptyAdValues, STEP_FIELDS, suggestTitle, valuesToInput, type AdFormValues,
} from "@/lib/listings/ad-form";
import { listingsApi } from "@/lib/listings/api";
import { storesApi } from "@/lib/sites/api";
import { formatPrice } from "@/lib/listings/format";
import { listingKeys, useModels, useTaxonomy } from "@/lib/listings/hooks";
import { FLAG_LABELS, STATUS_HINTS } from "@/lib/listings/status";
import type { OwnerAd, Taxonomy } from "@/lib/listings/types";
import { cn } from "@/lib/utils";
import { AdStatusActions } from "./ad-status-actions";
import { PhotoUploader } from "./photo-uploader";

const STEPS = [
  { id: "vehicle", label: "Vehicle" },
  { id: "details", label: "Details & price" },
  { id: "photos", label: "Photos" },
  { id: "review", label: "Review" },
] as const;
type Step = (typeof STEPS)[number]["id"];
const isFormStep = (step: Step) => step === "vehicle" || step === "details";

/**
 * Create or edit an ad in four steps. The first two are one form, saved as a draft when
 * leaving "Details" (so photos have an ad to belong to); photos upload as they are added;
 * the review step shows what moderation will see and submits. The step lives in the URL,
 * so a refresh or the back button keeps the seller's place.
 */
export function AdWizard({ ad, onRefresh }: { ad?: OwnerAd; onRefresh?: () => Promise<unknown> }) {
  const taxonomy = useTaxonomy();
  return (
    <QueryState query={taxonomy} loading={<Skeleton className="h-[480px] w-full" />}>
      {(loaded) => <Wizard taxonomy={loaded} ad={ad} onRefresh={onRefresh ?? (async () => undefined)} />}
    </QueryState>
  );
}

function Wizard({ taxonomy, ad, onRefresh }: { taxonomy: Taxonomy; ad?: OwnerAd; onRefresh: () => Promise<unknown> }) {
  const router = useRouter();
  const pathname = usePathname();
  const searchParams = useSearchParams();
  const queryClient = useQueryClient();
  const user = useAuthStore((state) => state.user);
  const [formError, setFormError] = useState<string | null>(null);
  const [drafting, setDrafting] = useState(false);
  // Dealers can post for their store; only asked when creating.
  const stores = useQuery({ queryKey: ["stores", "mine"], queryFn: storesApi.mine, enabled: !ad });
  const postableStores = (stores.data ?? []).filter((store) => store.role !== "EDITOR");
  const [storeId, setStoreId] = useState<string | undefined>(undefined);
  const dealerAd = ad ? ad.storeId != null : storeId != null;

  const requested = searchParams.get("step") as Step | null;
  const step: Step = requested && STEPS.some((s) => s.id === requested) && (ad || isFormStep(requested)) ? requested : "vehicle";

  const form = useForm<AdFormValues>({
    resolver: zodResolver(adSchema),
    defaultValues: ad ? adToValues(ad) : emptyAdValues({ country: user?.country, city: user?.city, phone: user?.phone }),
    mode: "onTouched",
  });
  const { register, handleSubmit, trigger, getValues, setValue, reset, setError, control, formState } = form;
  const { errors, isSubmitting, isDirty } = formState;
  // The vehicle and details are only saved with "Save and add photos": ask before leaving with them unsaved.
  useUnsavedChangesGuard(isFormStep(step) && isDirty && !isSubmitting);

  const navigate = (target: Step, adId = ad?.id) => {
    const base = adId && !ad ? `/seller/ads/${adId}` : pathname;
    router.push(`${base}?step=${target}`, { scroll: false });
    window.scrollTo({ top: 0, behavior: "smooth" });
  };

  const onInvalid = (invalid: FieldErrors<AdFormValues>) => {
    const fieldStep = (Object.keys(STEP_FIELDS) as (keyof typeof STEP_FIELDS)[]).find((name) =>
      (STEP_FIELDS[name] as readonly string[]).some((field) => field in invalid),
    );
    if (fieldStep && fieldStep !== step) navigate(fieldStep);
  };

  const persist = (target: Step) =>
    handleSubmit(async (values) => {
      setFormError(null);
      try {
        // Only a store's ad can be a pre-order.
        const input = valuesToInput(dealerAd ? values : { ...values, availability: "IN_STOCK" });
        const saved = ad ? await listingsApi.update(ad.id, input, ad.version) : await listingsApi.create({ ...input, storeId });
        queryClient.setQueryData(listingKeys.manage(saved.id), saved);
        void queryClient.invalidateQueries({ queryKey: ["ads", "mine"] });
        reset(adToValues(saved));
        if (ad?.status === "ACTIVE" && saved.status === "PENDING_REVIEW") {
          toast.info("Saved. Your changes go live after a quick review.");
        } else {
          toast.success(ad ? "Changes saved" : "Draft saved. Now add photos.");
        }
        if (saved.status === "ACTIVE" || saved.status === "PAUSED") void refreshAdPages(saved.slug).catch(() => undefined);
        navigate(target, saved.id);
      } catch (error) {
        if (isApiError(error) && error.code === "STALE_VERSION") {
          setFormError("This ad was changed somewhere else (another tab or device). Reload the page to get the latest version.");
          return;
        }
        setFormError(applyServerErrors(error, setError, AD_FIELDS));
      }
    }, onInvalid)();

  /** Drafts the description from what has been entered; the seller edits it (and can undo). */
  const draftDescription = async () => {
    const before = getValues("description");
    setDrafting(true);
    try {
      const draft = await listingsApi.draftDescription(valuesToInput(getValues()));
      setValue("description", draft.text, { shouldDirty: true, shouldValidate: true });
      toast.success(draft.source === "AI" ? "Drafted with AI from your details. Check it before posting."
        : "Drafted from your details. Add anything buyers should know.", {
        action: before ? { label: "Undo", onClick: () => setValue("description", before, { shouldDirty: true }) } : undefined,
      });
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setDrafting(false);
    }
  };

  const goTo = async (target: Step) => {
    if (target === step) return;
    // Leaving the form for photos or review: save first so they work on the latest content.
    if (isFormStep(step) && !isFormStep(target) && (isDirty || !ad)) {
      await persist(target);
      return;
    }
    if (step === "vehicle" && target === "details") {
      if (!(await trigger([...STEP_FIELDS.vehicle]))) return;
      if (!getValues("title")) setValue("title", suggestedTitle(), { shouldDirty: true });
    }
    navigate(target);
  };

  const [categoryId, brandId, modelId, year, showPhone, title, description, priceText, currency, availability] = useWatch({
    control,
    name: ["categoryId", "brandId", "modelId", "manufactureYear", "showPhone", "title", "description", "price", "currency", "availability"],
  });
  const { data: models = [], isLoading: modelsLoading } = useModels(brandId ? Number(brandId) : undefined);
  const bodyTypes = taxonomy.bodyTypes.filter((body) => !categoryId || body.categoryId === Number(categoryId));
  const brandName = taxonomy.brands.find((b) => String(b.id) === brandId)?.name;
  const modelName = models.find((m) => String(m.id) === modelId)?.name;
  const suggestedTitle = () => suggestTitle(year, brandName, modelName);
  const field = (name: keyof AdFormValues) => describedBy(name, errors[name]?.message);

  return (
    <div className="flex flex-col gap-6">
      <ol className="grid grid-cols-4 gap-2" aria-label="Steps">
        {STEPS.map((s, index) => {
          const current = s.id === step;
          const done = STEPS.findIndex((x) => x.id === step) > index;
          const locked = !ad && !isFormStep(s.id);
          return (
            <li key={s.id}>
              <button
                type="button"
                onClick={() => goTo(s.id)}
                disabled={locked || isSubmitting}
                aria-current={current ? "step" : undefined}
                className={cn(
                  "flex w-full flex-col items-start gap-1.5 border-t-4 pt-2 text-left text-xs font-medium sm:text-sm",
                  current ? "border-primary text-foreground" : done ? "border-primary/40 text-muted-foreground" : "border-muted text-muted-foreground",
                  locked && "cursor-not-allowed opacity-60",
                )}
              >
                <span className="flex items-center gap-1">
                  {done ? <CheckIcon aria-hidden className="size-3.5 text-primary" /> : <span className="tabular-nums">{index + 1}.</span>}
                  {s.label}
                  {done && <span className="sr-only">(done)</span>}
                </span>
              </button>
            </li>
          );
        })}
      </ol>

      {formError && <Alert variant="error">{formError}</Alert>}

      {isFormStep(step) && (
        <form
          noValidate
          onSubmit={(event) => {
            event.preventDefault();
            void goTo(step === "vehicle" ? "details" : "photos");
          }}
          className="flex flex-col gap-6"
        >
          {step === "vehicle" && (
            <Card className="gap-5">
              <div>
                <CardTitle>What are you selling?</CardTitle>
                <CardDescription>Accurate details help buyers find your vehicle in search.</CardDescription>
              </div>

              {postableStores.length > 0 && (
                <fieldset className="flex flex-col gap-2">
                  <legend className="caps mb-2.5 text-muted-foreground">Post as</legend>
                  <div className="grid gap-2 sm:grid-cols-2">
                    {[{ id: undefined, name: "Myself (private seller)" }, ...postableStores.map((store) => ({ id: store.id, name: `${store.name} (dealer)` }))].map((option) => (
                      <OptionCard key={option.id ?? "personal"} name="post-as" label={option.name}
                        checked={storeId === option.id} onChange={() => setStoreId(option.id)} />
                    ))}
                  </div>
                  <p className="text-xs text-muted-foreground">Dealer ads also appear on your store website.</p>
                </fieldset>
              )}

              {dealerAd && (
                <fieldset className="flex flex-col gap-2">
                  <legend className="caps mb-2.5 text-muted-foreground">Availability</legend>
                  <div className="grid gap-2 sm:grid-cols-2">
                    <OptionCard value="IN_STOCK" label="In stock" description="Here to see and buy now." {...register("availability")} />
                    <OptionCard value="PRE_ORDER" label="Pre-order (on its way)"
                      description="Buyers register for the places you set, and follow each step of the shipment." {...register("availability")} />
                  </div>
                  {availability === "PRE_ORDER" && (
                    <div className="mt-2 grid gap-4 sm:grid-cols-2">
                      <FormField id="expectedArrival" label="Arrives in" error={errors.expectedArrival?.message} hint="The month you expect it">
                        <Input type="month" placeholder="2027-03" {...field("expectedArrival")} {...register("expectedArrival")} />
                      </FormField>
                      <FormField id="originCountry" label="Comes from" error={errors.originCountry?.message}>
                        <NativeSelect {...field("originCountry")} {...register("originCountry")}>
                          <option value="">Choose a country</option>
                          {ORIGIN_OPTIONS.map((origin) => <option key={origin.code} value={origin.code}>{origin.name}</option>)}
                        </NativeSelect>
                      </FormField>
                    </div>
                  )}
                </fieldset>
              )}

              <fieldset className="flex flex-col gap-2" aria-describedby={errors.categoryId ? "categoryId-error" : undefined}>
                <legend className="caps mb-2.5 text-muted-foreground">Category</legend>
                <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
                  {taxonomy.categories.map((category) => (
                    <OptionCard key={category.id} name="category" label={category.name} className="p-3"
                      checked={categoryId === String(category.id)}
                      onChange={() => {
                        setValue("categoryId", String(category.id), { shouldDirty: true, shouldValidate: true });
                        setValue("bodyTypeId", "", { shouldDirty: true });
                      }} />
                  ))}
                </div>
                {errors.categoryId && <p id="categoryId-error" className="text-xs text-destructive">{errors.categoryId.message}</p>}
              </fieldset>

              <div className="grid gap-4 sm:grid-cols-2">
                <FormField id="brandId" label="Make" error={errors.brandId?.message}>
                  <NativeSelect {...field("brandId")} {...register("brandId", { onChange: () => setValue("modelId", "") })}>
                    <option value="">Choose a make</option>
                    <optgroup label="Popular">
                      {taxonomy.brands.filter((b) => b.popular).map((b) => <option key={`p-${b.id}`} value={b.id}>{b.name}</option>)}
                    </optgroup>
                    <optgroup label="All makes">
                      {taxonomy.brands.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
                    </optgroup>
                  </NativeSelect>
                </FormField>
                <FormField id="modelId" label="Model" error={errors.modelId?.message}>
                  <NativeSelect {...field("modelId")} {...register("modelId")} disabled={!brandId || modelsLoading}>
                    <option value="">{!brandId ? "Choose a make first" : modelsLoading ? "Loading models..." : "Choose a model"}</option>
                    {models.map((m) => <option key={m.id} value={m.id}>{m.name}</option>)}
                  </NativeSelect>
                </FormField>
                <FormField id="manufactureYear" label="Year of manufacture" error={errors.manufactureYear?.message}>
                  <Input inputMode="numeric" placeholder="e.g. 2017" {...field("manufactureYear")} {...register("manufactureYear")} />
                </FormField>
                <FormField id="registrationYear" label="Year registered" error={errors.registrationYear?.message} hint="Leave empty if unregistered">
                  <Input inputMode="numeric" placeholder="e.g. 2018" {...field("registrationYear")} {...register("registrationYear")} />
                </FormField>
              </div>

              <fieldset className="flex flex-col gap-2">
                <legend className="caps mb-2.5 text-muted-foreground">Condition</legend>
                <div className="grid grid-cols-1 gap-2 sm:grid-cols-3">
                  {taxonomy.conditions.map((condition) => (
                    <OptionCard key={condition.value} value={condition.value} label={condition.label} className="p-3" {...register("condition")} />
                  ))}
                </div>
              </fieldset>

              <div className="grid gap-4 sm:grid-cols-2">
                <FormField id="mileageKm" label="Mileage (km)" error={errors.mileageKm?.message}>
                  <Input inputMode="numeric" placeholder="e.g. 62000" {...field("mileageKm")} {...register("mileageKm")} />
                </FormField>
                <FormField id="bodyTypeId" label="Body type" error={errors.bodyTypeId?.message}>
                  <NativeSelect {...field("bodyTypeId")} {...register("bodyTypeId")}>
                    <option value="">Not specified</option>
                    {bodyTypes.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
                  </NativeSelect>
                </FormField>
                <FormField id="fuelType" label="Fuel" error={errors.fuelType?.message}>
                  <NativeSelect {...field("fuelType")} {...register("fuelType")}>
                    <option value="">Not specified</option>
                    {taxonomy.fuelTypes.map((o) => <option key={o.value} value={o.value}>{o.label}</option>)}
                  </NativeSelect>
                </FormField>
                <FormField id="transmission" label="Transmission" error={errors.transmission?.message}>
                  <NativeSelect {...field("transmission")} {...register("transmission")}>
                    <option value="">Not specified</option>
                    {taxonomy.transmissions.map((o) => <option key={o.value} value={o.value}>{o.label}</option>)}
                  </NativeSelect>
                </FormField>
                <FormField id="engineCc" label="Engine capacity (cc)" error={errors.engineCc?.message}>
                  <Input inputMode="numeric" placeholder="e.g. 1500" {...field("engineCc")} {...register("engineCc")} />
                </FormField>
                <FormField id="color" label="Colour" error={errors.color?.message}>
                  <Input placeholder="e.g. Pearl white" {...field("color")} {...register("color")} />
                </FormField>
              </div>
            </Card>
          )}

          {step === "details" && (
            <>
              <Card className="gap-5">
                <div>
                  <CardTitle>Describe it</CardTitle>
                  <CardDescription>Honest, detailed ads get more serious buyers. Phone numbers and links belong in the contact fields.</CardDescription>
                </div>
                <FormField id="title" label="Title" error={errors.title?.message} hint={`${title.length}/120`}>
                  <Input maxLength={120} {...field("title")} {...register("title")} />
                </FormField>
                {brandName && title !== suggestedTitle() && (
                  <button type="button" onClick={() => setValue("title", suggestedTitle(), { shouldDirty: true, shouldValidate: true })}
                    className="-mt-3 flex w-fit items-center gap-1 text-xs font-medium text-primary hover:underline">
                    <SparklesIcon className="size-3.5" /> Use &ldquo;{suggestedTitle()}&rdquo;
                  </button>
                )}
                <FormField id="description" label="Description" error={errors.description?.message} hint={`${description.length}/5000. Service history, recent repairs, extras, reason for selling.`}>
                  <Textarea rows={6} maxLength={5000} {...field("description")} {...register("description")} />
                </FormField>
                <Button type="button" variant="secondary" size="sm" onClick={draftDescription} disabled={drafting || !brandId || !modelId}
                  className="-mt-3 w-fit">
                  <SparklesIcon /> {drafting ? "Writing..." : description ? "Rewrite from my details" : "Write it for me"}
                </Button>
                <fieldset className="flex flex-col gap-2">
                  <legend className="caps mb-2.5 text-muted-foreground">Features</legend>
                  <div className="grid grid-cols-1 gap-x-4 gap-y-2 sm:grid-cols-2 lg:grid-cols-3">
                    {taxonomy.features.map((feature) => (
                      <label key={feature.value} className="flex cursor-pointer items-center gap-2 text-sm">
                        <input type="checkbox" value={feature.value} className="size-4 accent-primary" {...register("features")} />
                        {feature.label}
                      </label>
                    ))}
                  </div>
                </fieldset>
              </Card>

              <Card className="gap-5">
                <CardTitle>Price and location</CardTitle>
                <div className="grid gap-4 sm:grid-cols-2">
                  <FormField id="price" label={`Price (${currency})`} error={errors.price?.message}>
                    <Input inputMode="numeric" placeholder="e.g. 6750000" {...field("price")} {...register("price")} />
                  </FormField>
                  <label className="flex items-center gap-2 self-end pb-2.5 text-sm">
                    <input type="checkbox" className="size-4 accent-primary" {...register("negotiable")} /> Price is negotiable
                  </label>
                  <FormField id="country" label="Country" error={errors.country?.message}>
                    <NativeSelect {...field("country")} {...register("country", {
                      onChange: (event) => setValue("currency", CURRENCY_BY_COUNTRY[event.target.value] ?? "USD"),
                    })}>
                      {COUNTRIES.map((c) => <option key={c.code} value={c.code}>{c.name}</option>)}
                    </NativeSelect>
                  </FormField>
                  <FormField id="city" label="City" error={errors.city?.message}>
                    <Input autoComplete="address-level2" {...field("city")} {...register("city")} />
                  </FormField>
                  <FormField id="contactPhone" label="Contact phone" error={errors.contactPhone?.message}>
                    <Input type="tel" autoComplete="tel" {...field("contactPhone")} {...register("contactPhone")} />
                  </FormField>
                  <label className="flex items-center gap-2 self-end pb-2.5 text-sm">
                    <input type="checkbox" className="size-4 accent-primary" {...register("showPhone")} /> Show my number on the ad
                  </label>
                </div>
                {!showPhone && <p className="text-xs text-muted-foreground">Buyers will contact you through chat only.</p>}
                <PricePreview value={priceText} currency={currency} />
              </Card>
            </>
          )}

          <div className="flex justify-between gap-2">
            {step === "details" ? (
              <Button type="button" variant="ghost" onClick={() => goTo("vehicle")}>Back</Button>
            ) : <span />}
            <Button type="submit" pending={isSubmitting}>
              {step === "vehicle" ? "Continue" : ad && !isDirty ? "Continue to photos" : "Save and add photos"}
            </Button>
          </div>
        </form>
      )}

      {step === "photos" && ad && (
        <>
          <Card className="gap-5">
            <div>
              <CardTitle>Photos</CardTitle>
              <CardDescription>Add at least one. Ads with 6 or more photos get far more enquiries.</CardDescription>
            </div>
            <PhotoUploader ad={ad} onChanged={onRefresh} />
          </Card>
          <div className="flex justify-between gap-2">
            <Button variant="ghost" onClick={() => goTo("details")}>Back</Button>
            <Button onClick={() => goTo("review")}>Continue to review</Button>
          </div>
        </>
      )}

      {step === "review" && ad && <Review ad={ad} onChange={(updated) => {
        if (updated) queryClient.setQueryData(listingKeys.manage(updated.id), updated);
        else router.push("/seller/ads");
        void queryClient.invalidateQueries({ queryKey: ["ads", "mine"] });
      }} />}
    </div>
  );
}

function PricePreview({ value, currency }: { value: string; currency: string }) {
  if (!/^\d+$/.test(value) || Number(value) <= 0) return null;
  return <p className="text-sm text-muted-foreground">Buyers will see <span className="font-semibold text-foreground">{formatPrice(Number(value), currency)}</span></p>;
}

function Review({ ad, onChange }: { ad: OwnerAd; onChange: (ad: OwnerAd | null) => void }) {
  const ready = ad.photos.filter((photo) => photo.status === "READY");
  const cover = [...ready].sort((a, b) => a.sortOrder - b.sortOrder)[0];
  const checks = [
    { ok: ready.length > 0, text: "At least one photo", required: true },
    { ok: ready.length >= 6, text: "6 or more photos (recommended)" },
    { ok: (ad.description?.length ?? 0) >= 80, text: "A detailed description (recommended)" },
    { ok: ad.vehicle.mileageKm != null || ad.vehicle.condition === "BRAND_NEW", text: "Mileage" },
  ];

  return (
    <div className="flex flex-col gap-4">
      <Card className="gap-4">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <CardTitle>Ready to publish?</CardTitle>
          <AdStatusBadge status={ad.status} />
        </div>
        <p className="text-sm text-muted-foreground">{STATUS_HINTS[ad.status]}</p>
        <SlotNotice ad={ad} onChange={onChange} />
        {ad.rejectionReason && <Alert variant="error"><span className="font-medium">Why it wasn&apos;t approved:</span> {ad.rejectionReason}</Alert>}
        {ad.moderationFlags.length > 0 && (
          <Alert>
            <p className="font-medium">A moderator will check:</p>
            <ul className="list-disc pl-5">
              {ad.moderationFlags.map((flag) => <li key={flag}>{FLAG_LABELS[flag] ?? flag}</li>)}
            </ul>
          </Alert>
        )}
        <div className="flex flex-col gap-4 sm:flex-row">
          <div className="relative aspect-[4/3] w-full shrink-0 overflow-hidden rounded-lg bg-subtle sm:w-56">
            {/* eslint-disable-next-line @next/next/no-img-element -- small preview of an already-resized thumbnail */}
            {cover?.thumbUrl && <img src={cover.thumbUrl} alt="" className="size-full object-cover" />}
          </div>
          <div className="flex min-w-0 flex-col gap-1">
            <p className="font-semibold">{ad.title}</p>
            <Price amount={ad.price} currency={ad.currency} size="lg" />
            <p className="text-sm text-muted-foreground">
              {[ad.vehicle.manufactureYear, ad.vehicle.brand, ad.vehicle.model].join(" ")} &middot; {ad.city}
            </p>
            <p className="text-sm text-muted-foreground">{ready.length} photo{ready.length === 1 ? "" : "s"}</p>
          </div>
        </div>
        <ul className="grid gap-1.5 text-sm">
          {checks.map((check) => (
            <li key={check.text} className={cn("flex items-center gap-2", !check.ok && "text-muted-foreground")}>
              <CheckIcon className={cn("size-4", check.ok ? "text-success" : check.required ? "text-destructive" : "text-muted-foreground/40")} />
              {check.text}
            </li>
          ))}
        </ul>
      </Card>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <AdStatusActions ad={ad} onChange={onChange} showEdit={false} />
        {(ad.status === "ACTIVE" || ad.status === "SOLD") && (
          <Button variant="link" asChild>
            <Link href={`/ads/${ad.slug}`} target="_blank">
              View public page <ExternalLinkIcon />
            </Link>
          </Button>
        )}
      </div>
    </div>
  );
}
