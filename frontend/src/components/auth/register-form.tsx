"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { StoreIcon } from "lucide-react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { useState } from "react";
import { useForm, useWatch } from "react-hook-form";
import { toast } from "sonner";
import { z } from "zod";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { describedBy, FormField } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import { OptionCard } from "@/components/ui/option-card";
import { PasswordInput } from "@/components/ui/password-input";
import { errorMessage } from "@/lib/api/problem";
import { authApi } from "@/lib/auth/api";
import { passwordProblems } from "@/lib/auth/password";
import { safeNext } from "@/lib/auth/redirect";
import { COUNTRIES } from "@/lib/auth/types";
import { applyServerErrors } from "@/lib/forms";
import { useCustomerSite } from "@/lib/sites/customer";
import { AuthHeading } from "./auth-heading";
import { GoogleButton } from "./google-button";
import { PasswordStrength } from "./password-strength";

const schema = z
  .object({
    firstName: z.string().trim().min(1, "Enter your first name").max(100),
    lastName: z.string().trim().max(100).optional(),
    email: z.email("Enter a valid email address"),
    password: z.string().superRefine((value, ctx) => {
      const [problem] = passwordProblems(value);
      if (problem) ctx.addIssue({ code: "custom", message: problem });
    }),
    country: z.string().length(2, "Choose your country"),
    city: z.string().trim().max(100).optional(),
    phone: z.string().trim().max(30).regex(/^[+0-9 ()-]*$/, "Use digits, spaces and + ( ) - only").optional(),
    seller: z.boolean(),
    terms: z.literal(true, "Please accept the terms to continue"),
  })
  // Field rules above run independently; this cross-field rule runs once every field is valid.
  .superRefine((values, ctx) => {
    const [problem] = passwordProblems(values.password, values.email);
    if (problem) ctx.addIssue({ code: "custom", path: ["password"], message: problem });
  });

type Values = z.input<typeof schema>;

const FIELDS = ["firstName", "lastName", "email", "password", "country", "city", "phone"] as const;
const MARKETPLACE_URL = process.env.NEXT_PUBLIC_MARKETPLACE_URL ?? "http://localhost:3000";

/**
 * MarketWave's sign-up; on a dealer's site, an account with that dealer only (no Google, no
 * selling). The terms are MarketWave's either way: it runs the dealer's site.
 */
export function RegisterForm() {
  const router = useRouter();
  const site = useCustomerSite();
  const legal = site ? MARKETPLACE_URL : "";
  const next = safeNext(useSearchParams().get("next"), "/account");
  const [formError, setFormError] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    control,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<Values>({
    resolver: zodResolver(schema),
    defaultValues: { country: site?.country ?? "LK", seller: false, password: "" },
  });
  const password = useWatch({ control, name: "password" }) ?? "";

  const onSubmit = handleSubmit(async (values) => {
    setFormError(null);
    try {
      await authApi.register({
        email: values.email,
        password: values.password,
        firstName: values.firstName,
        lastName: values.lastName || undefined,
        phone: values.phone || undefined,
        country: values.country,
        city: values.city || undefined,
        seller: !site && values.seller,
      });
      toast.success("Account created. Check your email to confirm your address.");
      router.replace(next);
    } catch (error) {
      setFormError(applyServerErrors(error, setError, FIELDS));
    }
  });

  const onGoogle = async (credential: string) => {
    try {
      await authApi.google(credential);
      router.replace(next);
    } catch (error) {
      setFormError(errorMessage(error));
    }
  };

  return (
    <div className="flex flex-col gap-6">
      <AuthHeading title="Create account">
        Already have one?{" "}
        <Link href="/login" className="font-semibold text-primary hover:underline">
          Sign in
        </Link>
      </AuthHeading>

      {!site && <GoogleButton onCredential={onGoogle} />}

      {formError && <Alert variant="error">{formError}</Alert>}

      <form method="post" onSubmit={onSubmit} noValidate className="flex flex-col gap-4">
        <div className="grid gap-4 sm:grid-cols-2">
          <FormField id="firstName" label="First name" error={errors.firstName?.message}>
            <Input autoComplete="given-name" {...describedBy("firstName", errors.firstName?.message)} {...register("firstName")} />
          </FormField>
          <FormField id="lastName" label="Last name" error={errors.lastName?.message}>
            <Input autoComplete="family-name" {...describedBy("lastName", errors.lastName?.message)} {...register("lastName")} />
          </FormField>
        </div>

        <FormField id="email" label="Email" error={errors.email?.message}>
          <Input type="email" autoComplete="email" {...describedBy("email", errors.email?.message)} {...register("email")} />
        </FormField>

        <FormField id="password" label="Password" error={errors.password?.message} hint="At least 8 characters with a letter and a number">
          <PasswordInput autoComplete="new-password" {...describedBy("password", errors.password?.message)} {...register("password")} />
          <PasswordStrength password={password} />
        </FormField>

        <div className="grid gap-4 sm:grid-cols-2">
          <FormField id="country" label="Country" error={errors.country?.message}>
            <NativeSelect autoComplete="country" {...describedBy("country", errors.country?.message)} {...register("country")}>
              {COUNTRIES.map((country) => (
                <option key={country.code} value={country.code}>
                  {country.name}
                </option>
              ))}
            </NativeSelect>
          </FormField>
          <FormField id="city" label="City" error={errors.city?.message}>
            <Input autoComplete="address-level2" {...describedBy("city", errors.city?.message)} {...register("city")} />
          </FormField>
        </div>

        <FormField id="phone" label="Phone (optional)" error={errors.phone?.message}
          hint={site ? `So ${site.name} can call you about your pre-orders` : "Shown to buyers only if you choose to"}>
          <Input type="tel" autoComplete="tel" {...describedBy("phone", errors.phone?.message)} {...register("phone")} />
        </FormField>

        {!site && (
          <OptionCard type="checkbox" icon={<StoreIcon />} label="I want to sell vehicles"
            description="Post ads, and open your own dealer website if you have a showroom. You can switch this on later."
            {...register("seller")} />
        )}

        <label className="flex items-start gap-2 text-sm">
          <input type="checkbox" className="mt-0.5 size-4 accent-[var(--primary)]" {...register("terms")} />
          <span>
            I agree to the{" "}
            <Link href={`${legal}/terms`} target="_blank" className="font-medium text-primary hover:underline">
              terms
            </Link>{" "}
            and{" "}
            <Link href={`${legal}/privacy`} target="_blank" className="font-medium text-primary hover:underline">
              privacy policy
            </Link>
            {site && " of MarketWave, which runs this website"}
            <span className="sr-only"> (they open in a new tab)</span>.
          </span>
        </label>
        {errors.terms && <p className="-mt-2 text-xs text-destructive">{errors.terms.message}</p>}

        <Button type="submit" size="lg" pending={isSubmitting} className="mt-1">
          Create account
        </Button>
      </form>
    </div>
  );
}
