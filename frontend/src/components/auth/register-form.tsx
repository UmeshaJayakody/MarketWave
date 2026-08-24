"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { CarFrontIcon, StoreIcon } from "lucide-react";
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
import { PasswordInput } from "@/components/ui/password-input";
import { errorMessage } from "@/lib/api/problem";
import { authApi } from "@/lib/auth/api";
import { passwordProblems } from "@/lib/auth/password";
import { safeNext } from "@/lib/auth/redirect";
import { COUNTRIES } from "@/lib/auth/types";
import { applyServerErrors } from "@/lib/forms";
import { cn } from "@/lib/utils";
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

export function RegisterForm() {
  const router = useRouter();
  const next = safeNext(useSearchParams().get("next"), "/account");
  const [formError, setFormError] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    control,
    setValue,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<Values>({
    resolver: zodResolver(schema),
    defaultValues: { country: "LK", seller: false, password: "" },
  });
  const seller = useWatch({ control, name: "seller" });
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
        seller: values.seller,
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
      <div className="flex flex-col gap-1">
        <h1 className="text-[2.25rem] leading-none font-bold tracking-[-0.04em]">Create your account</h1>
        <p className="text-sm text-muted-foreground">
          Already have one?{" "}
          <Link href="/login" className="font-medium text-primary hover:underline">
            Sign in
          </Link>
        </p>
      </div>

      <GoogleButton onCredential={onGoogle} />

      {formError && <Alert variant="error">{formError}</Alert>}

      <form onSubmit={onSubmit} noValidate className="flex flex-col gap-4">
        <fieldset className="grid grid-cols-2 gap-3">
          <legend className="caps mb-2.5 text-muted-foreground">I&apos;m here to</legend>
          {[
            { value: false, label: "Buy a vehicle", icon: CarFrontIcon },
            { value: true, label: "Sell vehicles", icon: StoreIcon },
          ].map(({ value, label, icon: Icon }) => (
            <button
              key={label}
              type="button"
              aria-pressed={seller === value}
              onClick={() => setValue("seller", value)}
              className={cn(
                "flex flex-col items-center gap-2 rounded-lg border p-3 text-sm font-medium transition",
                seller === value ? "border-primary bg-primary/5 text-primary" : "hover:bg-muted",
              )}
            >
              <Icon className="size-5" />
              {label}
            </button>
          ))}
        </fieldset>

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

        <FormField id="phone" label="Phone (optional)" error={errors.phone?.message} hint="Shown to buyers only if you choose to">
          <Input type="tel" autoComplete="tel" {...describedBy("phone", errors.phone?.message)} {...register("phone")} />
        </FormField>

        <label className="flex items-start gap-2 text-sm">
          <input type="checkbox" className="mt-0.5 size-4 accent-[var(--primary)]" {...register("terms")} />
          <span>
            I agree to the{" "}
            <Link href="/terms" className="text-primary hover:underline">
              terms
            </Link>{" "}
            and{" "}
            <Link href="/privacy" className="text-primary hover:underline">
              privacy policy
            </Link>
            .
          </span>
        </label>
        {errors.terms && <p className="-mt-2 text-xs text-destructive">{errors.terms.message}</p>}

        <Button type="submit" size="lg" disabled={isSubmitting}>
          {isSubmitting ? "Creating account..." : "Create account"}
        </Button>
      </form>
    </div>
  );
}
