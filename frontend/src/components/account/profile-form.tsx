"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { StoreIcon } from "lucide-react";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { toast } from "sonner";
import { z } from "zod";
import { Alert } from "@/components/ui/alert";
import { Avatar } from "@/components/ui/avatar";
import { Button } from "@/components/ui/button";
import { Card, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { describedBy, FormField } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import { refreshSession } from "@/lib/api/client";
import { errorMessage } from "@/lib/api/problem";
import { accountApi } from "@/lib/auth/api";
import { hasRole, useAuthStore } from "@/lib/auth/store";
import { COUNTRIES, type User } from "@/lib/auth/types";
import { applyServerErrors } from "@/lib/forms";

const schema = z.object({
  firstName: z.string().trim().min(1, "Enter your first name").max(100),
  lastName: z.string().trim().max(100),
  phone: z.string().trim().max(30).regex(/^[+0-9 ()-]*$/, "Use digits, spaces and + ( ) - only"),
  country: z.string().length(2),
  city: z.string().trim().max(100),
  avatarUrl: z.union([z.literal(""), z.url({ protocol: /^https$/, error: "Use an https:// image URL" })]),
});
type Values = z.infer<typeof schema>;

const FIELDS = ["firstName", "lastName", "phone", "country", "city", "avatarUrl"] as const;

function toValues(user: User): Values {
  return {
    firstName: user.firstName,
    lastName: user.lastName ?? "",
    phone: user.phone ?? "",
    country: user.country,
    city: user.city ?? "",
    avatarUrl: user.avatarUrl ?? "",
  };
}

export function ProfileForm() {
  const user = useAuthStore((state) => state.user)!;
  const setUser = useAuthStore((state) => state.setUser);
  const [formError, setFormError] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    reset,
    setError,
    formState: { errors, isSubmitting, isDirty },
  } = useForm<Values>({ resolver: zodResolver(schema), defaultValues: toValues(user) });

  const onSubmit = handleSubmit(async (values) => {
    setFormError(null);
    try {
      const updated = await accountApi.updateProfile({
        ...values,
        lastName: values.lastName || undefined,
        phone: values.phone || undefined,
        city: values.city || undefined,
        avatarUrl: values.avatarUrl || undefined,
      });
      setUser(updated);
      reset(toValues(updated));
      toast.success("Profile saved");
    } catch (error) {
      setFormError(applyServerErrors(error, setError, FIELDS));
    }
  });

  const [upgrading, setUpgrading] = useState(false);
  const becomeSeller = async () => {
    setUpgrading(true);
    try {
      await accountApi.becomeSeller();
      // New roles are in the next access token.
      await refreshSession();
      toast.success("You can now post ads as a seller");
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setUpgrading(false);
    }
  };

  return (
    <div className="flex flex-col gap-6">
      <Card>
        <CardHeader className="flex-row items-center gap-4">
          <Avatar name={user.displayName} src={user.avatarUrl} className="size-14 text-lg" />
          <div>
            <CardTitle>{user.displayName}</CardTitle>
            <CardDescription>
              Member since {new Date(user.createdAt).toLocaleDateString(undefined, { month: "long", year: "numeric" })}
            </CardDescription>
          </div>
        </CardHeader>

        {formError && <Alert variant="error">{formError}</Alert>}

        <form method="post" onSubmit={onSubmit} noValidate className="grid gap-4 sm:grid-cols-2">
          <FormField id="firstName" label="First name" error={errors.firstName?.message}>
            <Input autoComplete="given-name" {...describedBy("firstName", errors.firstName?.message)} {...register("firstName")} />
          </FormField>
          <FormField id="lastName" label="Last name" error={errors.lastName?.message}>
            <Input autoComplete="family-name" {...describedBy("lastName", errors.lastName?.message)} {...register("lastName")} />
          </FormField>
          <FormField id="email" label="Email" hint="Contact support to change your email">
            <Input id="email" value={user.email} disabled readOnly />
          </FormField>
          <FormField id="phone" label="Phone" error={errors.phone?.message}>
            <Input type="tel" autoComplete="tel" {...describedBy("phone", errors.phone?.message)} {...register("phone")} />
          </FormField>
          <FormField id="country" label="Country" error={errors.country?.message}>
            <NativeSelect {...describedBy("country", errors.country?.message)} {...register("country")}>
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
          <FormField id="avatarUrl" label="Photo URL" error={errors.avatarUrl?.message} className="sm:col-span-2" hint="Photo uploads arrive with listings">
            <Input type="url" placeholder="https://" {...describedBy("avatarUrl", errors.avatarUrl?.message)} {...register("avatarUrl")} />
          </FormField>
          <div className="sm:col-span-2">
            <Button type="submit" pending={isSubmitting} disabled={!isDirty}>
              Save changes
            </Button>
          </div>
        </form>
      </Card>

      {/* A dealer website's customers don't sell. */}
      {!hasRole(user, "SELLER") && !hasRole(user, "CUSTOMER") && (
        <Card className="gap-4 sm:flex-row sm:items-center sm:justify-between">
          <div className="flex items-start gap-3 sm:items-center">
            <StoreIcon className="size-6 shrink-0 text-primary" />
            <div>
              <CardTitle>Start selling</CardTitle>
              <CardDescription>Post vehicle ads, and open your own dealer website.</CardDescription>
            </div>
          </div>
          <Button variant="accent" onClick={becomeSeller} pending={upgrading} className="w-full sm:w-auto">
            Become a seller
          </Button>
        </Card>
      )}
    </div>
  );
}
