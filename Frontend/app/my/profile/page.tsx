'use client';

import { useEffect } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { toast } from 'sonner';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { User, Mail, Phone, MapPin, Save } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Select } from '@/components/ui/select';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Avatar } from '@/components/ui/avatar';
import { authApi } from '@/lib/api/auth';
import { useAuthStore } from '@/lib/store/auth-store';

const schema = z.object({
  firstName: z.string().min(1, 'Required'),
  lastName: z.string().min(1, 'Required'),
  phone: z.string().optional(),
  country: z.string().optional(),
  city: z.string().optional(),
  address: z.string().optional(),
});
type FormData = z.infer<typeof schema>;

export default function ProfilePage() {
  const { user, updateUser } = useAuthStore();
  const { register, handleSubmit, reset, formState: { errors, isDirty } } = useForm<FormData>({
    resolver: zodResolver(schema),
    defaultValues: {
      firstName: user?.firstName ?? '',
      lastName: user?.lastName ?? '',
      phone: user?.phone ?? '',
      country: user?.country ?? '',
      city: user?.city ?? '',
      address: user?.address ?? '',
    },
  });

  useEffect(() => { if (user) reset(user as FormData); }, [user, reset]);

  const mutation = useMutation({
    mutationFn: authApi.updateMe,
    onSuccess: (updated) => {
      updateUser(updated);
      toast.success('Profile updated');
    },
    onError: () => toast.error('Failed to update profile'),
  });

  return (
    <div className="container py-8 max-w-xl mx-auto">
      <h1 className="text-xl font-bold text-[#0f172a] mb-6">My Profile</h1>

      <Card className="mb-5">
        <CardContent className="p-5 flex items-center gap-4">
          <Avatar src={user?.avatarUrl} name={`${user?.firstName} ${user?.lastName}`} size="xl" />
          <div>
            <p className="font-semibold text-[#0f172a]">{user?.firstName} {user?.lastName}</p>
            <p className="text-sm text-[#6b7280]">{user?.email}</p>
            <p className="text-xs text-[#9ca3af] mt-0.5 capitalize">{user?.role?.toLowerCase()} account</p>
          </div>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Personal Details</CardTitle>
        </CardHeader>
        <CardContent className="p-5">
          <form onSubmit={handleSubmit((d) => mutation.mutate(d))} className="space-y-4">
            <div className="grid grid-cols-2 gap-3">
              <div>
                <Label required>First Name</Label>
                <Input icon={<User className="w-4 h-4" />} {...register('firstName')} error={errors.firstName?.message} className="mt-1.5" />
              </div>
              <div>
                <Label required>Last Name</Label>
                <Input {...register('lastName')} error={errors.lastName?.message} className="mt-1.5" />
              </div>
            </div>
            <div>
              <Label>Email</Label>
              <Input value={user?.email ?? ''} icon={<Mail className="w-4 h-4" />} disabled className="mt-1.5" />
              <p className="text-xs text-[#9ca3af] mt-1">Email cannot be changed</p>
            </div>
            <div>
              <Label>Phone</Label>
              <Input type="tel" placeholder="+94 77 123 4567" icon={<Phone className="w-4 h-4" />} {...register('phone')} className="mt-1.5" />
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div>
                <Label>Country</Label>
                <Select {...register('country')} className="mt-1.5">
                  <option value="">Select country</option>
                  <option value="LK">Sri Lanka</option>
                  <option value="MV">Maldives</option>
                  <option value="SG">Singapore</option>
                  <option value="AU">Australia</option>
                </Select>
              </div>
              <div>
                <Label>City</Label>
                <Input placeholder="Colombo" {...register('city')} className="mt-1.5" />
              </div>
            </div>
            <div>
              <Label>Address</Label>
              <Input placeholder="Street address" icon={<MapPin className="w-4 h-4" />} {...register('address')} className="mt-1.5" />
            </div>
            <Button type="submit" loading={mutation.isPending} disabled={!isDirty} className="w-full">
              <Save className="w-4 h-4" />
              Save Changes
            </Button>
          </form>
        </CardContent>
      </Card>
    </div>
  );
}
