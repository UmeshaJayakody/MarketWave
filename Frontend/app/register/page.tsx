'use client';

import { Suspense, useState } from 'react';
import Link from 'next/link';
import { useRouter, useSearchParams } from 'next/navigation';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { toast } from 'sonner';
import { Car, Eye, EyeOff, Mail, Lock, User, Phone } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Select } from '@/components/ui/select';
import { authApi } from '@/lib/api/auth';
import { useAuthStore } from '@/lib/store/auth-store';

const schema = z.object({
  firstName: z.string().min(1, 'First name is required'),
  lastName: z.string().min(1, 'Last name is required'),
  email: z.string().email('Invalid email address'),
  phone: z.string().optional(),
  password: z.string().min(8, 'Password must be at least 8 characters'),
  confirmPassword: z.string(),
  role: z.enum(['BUYER', 'SELLER']),
  country: z.string().min(1, 'Country is required'),
}).refine((d) => d.password === d.confirmPassword, {
  message: "Passwords don't match",
  path: ['confirmPassword'],
});
type FormData = z.infer<typeof schema>;

function RegisterForm() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const defaultRole = (searchParams.get('role') as 'BUYER' | 'SELLER') ?? 'BUYER';
  const { setAuth } = useAuthStore();
  const [showPassword, setShowPassword] = useState(false);

  const { register, handleSubmit, watch, formState: { errors, isSubmitting } } = useForm<FormData>({
    resolver: zodResolver(schema),
    defaultValues: { role: defaultRole, country: 'LK' },
  });
  const role = watch('role');

  async function onSubmit(data: FormData) {
    try {
      const { confirmPassword, ...payload } = data;
      const res = await authApi.register(payload);
      setAuth(res.user, res.accessToken);
      toast.success('Account created successfully!');
      router.push(role === 'SELLER' ? '/seller/dashboard' : '/');
    } catch (err: unknown) {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message;
      toast.error(msg ?? 'Registration failed. Please try again.');
    }
  }

  return (
    <div className="min-h-[calc(100vh-4rem)] flex items-center justify-center py-12 px-4">
      <div className="w-full max-w-md">
        <div className="flex flex-col items-center mb-8">
          <div className="w-10 h-10 bg-[#1a56db] rounded-[10px] flex items-center justify-center mb-4">
            <Car className="w-5 h-5 text-white" />
          </div>
          <h1 className="text-2xl font-bold text-[#0f172a]">Create account</h1>
          <p className="text-sm text-[#6b7280] mt-1">Join thousands of buyers and sellers</p>
        </div>

        <div className="glass-card p-6">
          {/* Role tabs */}
          <div className="flex gap-1 p-1 bg-[#f0f4ff] rounded-[8px] mb-5">
            {(['BUYER', 'SELLER'] as const).map((r) => (
              <label key={r} className="flex-1 cursor-pointer">
                <input type="radio" value={r} {...register('role')} className="sr-only" />
                <div className={`text-center py-1.5 rounded-[6px] text-sm font-medium transition-all ${role === r ? 'bg-white text-[#1a56db] shadow-sm' : 'text-[#6b7280] hover:text-[#374151]'}`}>
                  {r === 'BUYER' ? 'Buyer' : 'Seller / Dealer'}
                </div>
              </label>
            ))}
          </div>

          <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1.5">
                <Label htmlFor="firstName" required>First name</Label>
                <Input
                  id="firstName"
                  placeholder="John"
                  icon={<User className="w-4 h-4" />}
                  error={errors.firstName?.message}
                  {...register('firstName')}
                />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="lastName" required>Last name</Label>
                <Input
                  id="lastName"
                  placeholder="Doe"
                  error={errors.lastName?.message}
                  {...register('lastName')}
                />
              </div>
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="email" required>Email</Label>
              <Input
                id="email"
                type="email"
                placeholder="you@example.com"
                icon={<Mail className="w-4 h-4" />}
                error={errors.email?.message}
                {...register('email')}
              />
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="phone">Phone (optional)</Label>
              <Input
                id="phone"
                type="tel"
                placeholder="+94 77 123 4567"
                icon={<Phone className="w-4 h-4" />}
                error={errors.phone?.message}
                {...register('phone')}
              />
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="country" required>Country</Label>
              <Select id="country" error={errors.country?.message} {...register('country')}>
                <option value="LK">Sri Lanka</option>
                <option value="MV">Maldives</option>
                <option value="SG">Singapore</option>
                <option value="AU">Australia</option>
                <option value="GB">United Kingdom</option>
                <option value="US">United States</option>
              </Select>
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="password" required>Password</Label>
              <Input
                id="password"
                type={showPassword ? 'text' : 'password'}
                placeholder="Min. 8 characters"
                icon={<Lock className="w-4 h-4" />}
                iconRight={
                  <button type="button" onClick={() => setShowPassword(!showPassword)} className="text-[#9ca3af] hover:text-[#374151]">
                    {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                  </button>
                }
                error={errors.password?.message}
                {...register('password')}
              />
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="confirmPassword" required>Confirm password</Label>
              <Input
                id="confirmPassword"
                type={showPassword ? 'text' : 'password'}
                placeholder="Repeat your password"
                icon={<Lock className="w-4 h-4" />}
                error={errors.confirmPassword?.message}
                {...register('confirmPassword')}
              />
            </div>

            <p className="text-xs text-[#9ca3af]">
              By creating an account, you agree to our{' '}
              <Link href="/terms" className="text-[#1a56db] hover:underline">Terms</Link>
              {' '}and{' '}
              <Link href="/privacy" className="text-[#1a56db] hover:underline">Privacy Policy</Link>.
            </p>

            <Button type="submit" loading={isSubmitting} className="w-full">
              Create Account
            </Button>
          </form>
        </div>

        <p className="text-center text-sm text-[#6b7280] mt-5">
          Already have an account?{' '}
          <Link href="/login" className="text-[#1a56db] font-medium hover:underline">Sign in</Link>
        </p>
      </div>
    </div>
  );
}

export default function RegisterPage() {
  return (
    <Suspense>
      <RegisterForm />
    </Suspense>
  );
}
