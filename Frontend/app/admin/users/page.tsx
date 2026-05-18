'use client';

import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import { Search, Users, Shield, ShieldOff } from 'lucide-react';
import { Input } from '@/components/ui/input';
import { Button } from '@/components/ui/button';
import { StatusBadge } from '@/components/ui/badge';
import { Avatar } from '@/components/ui/avatar';
import { Skeleton } from '@/components/ui/loading';
import { Pagination } from '@/components/ui/pagination';
import { EmptyState } from '@/components/ui/empty-state';
import { adminApi } from '@/lib/api/admin';
import { formatDistanceToNow } from 'date-fns';

export default function AdminUsersPage() {
  const qc = useQueryClient();
  const [page, setPage] = useState(1);
  const [q, setQ] = useState('');

  const { data, isLoading } = useQuery({
    queryKey: ['admin-users', page, q],
    queryFn: () => adminApi.getUsers({ page: page - 1, q: q || undefined }),
    staleTime: 30_000,
  });

  const updateMutation = useMutation({
    mutationFn: ({ id, updates }: { id: string; updates: Record<string, unknown> }) =>
      adminApi.updateUser(id, updates),
    onSuccess: () => {
      toast.success('User updated');
      qc.invalidateQueries({ queryKey: ['admin-users'] });
    },
    onError: () => toast.error('Failed to update user'),
  });

  const users = data?.content ?? [];

  return (
    <div className="container py-8">
      <div className="flex items-center gap-3 mb-6">
        <div className="w-9 h-9 rounded-xl bg-[#e8f0fe] flex items-center justify-center">
          <Users className="w-5 h-5 text-[#1a56db]" />
        </div>
        <div>
          <h1 className="text-xl font-bold text-[#0f172a]">User Management</h1>
          <p className="text-sm text-[#6b7280]">Review accounts, change roles, and manage access</p>
        </div>
      </div>

      <div className="mb-5">
        <Input
          placeholder="Search by name or email..."
          value={q}
          onChange={(e) => setQ(e.target.value)}
          icon={<Search className="w-4 h-4" />}
        />
      </div>

      {isLoading ? (
        <div className="space-y-3">
          {Array.from({ length: 6 }).map((_, i) => <Skeleton key={i} className="h-16 rounded-[14px]" />)}
        </div>
      ) : users.length === 0 ? (
        <EmptyState icon={<Users className="w-7 h-7 text-[#1a56db]/60" />} title="No users found" description="Try adjusting your search." />
      ) : (
        <div className="glass-card overflow-hidden">
          <table className="w-full">
            <thead>
              <tr className="border-b border-black/[0.06]">
                <th className="text-left text-xs font-medium text-[#9ca3af] px-4 py-3">User</th>
                <th className="text-left text-xs font-medium text-[#9ca3af] px-4 py-3 hidden md:table-cell">Role</th>
                <th className="text-left text-xs font-medium text-[#9ca3af] px-4 py-3 hidden lg:table-cell">Joined</th>
                <th className="text-left text-xs font-medium text-[#9ca3af] px-4 py-3">Status</th>
                <th className="text-right text-xs font-medium text-[#9ca3af] px-4 py-3">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-black/[0.04]">
              {users.map((user) => (
                <tr key={user.id} className="hover:bg-black/[0.015]">
                  <td className="px-4 py-3">
                    <div className="flex items-center gap-3">
                      <Avatar size="sm" name={user.firstName} />
                      <div className="min-w-0">
                        <p className="text-sm font-medium text-[#0f172a] truncate">
                          {user.firstName} {user.lastName}
                        </p>
                        <p className="text-xs text-[#9ca3af] truncate">{user.email}</p>
                      </div>
                    </div>
                  </td>
                  <td className="px-4 py-3 hidden md:table-cell">
                    <span className="text-xs font-medium text-[#374151] bg-[#f0f4ff] px-2 py-0.5 rounded-full">
                      {user.role}
                    </span>
                  </td>
                  <td className="px-4 py-3 text-xs text-[#9ca3af] hidden lg:table-cell">
                    {user.createdAt ? formatDistanceToNow(new Date(user.createdAt), { addSuffix: true }) : '—'}
                  </td>
                  <td className="px-4 py-3">
                    <StatusBadge status={user.isEmailVerified ? 'ACTIVE' : 'PENDING'} />
                  </td>
                  <td className="px-4 py-3">
                    <div className="flex items-center justify-end gap-2">
                      {user.role !== 'ADMIN' ? (
                        <Button
                          size="sm"
                          variant="outline"
                          onClick={() => updateMutation.mutate({ id: user.id, updates: { role: 'ADMIN' } })}
                          title="Grant admin"
                        >
                          <Shield className="w-3.5 h-3.5" />
                        </Button>
                      ) : (
                        <Button
                          size="sm"
                          variant="outline"
                          onClick={() => updateMutation.mutate({ id: user.id, updates: { role: 'BUYER' } })}
                          title="Remove admin"
                        >
                          <ShieldOff className="w-3.5 h-3.5" />
                        </Button>
                      )}
                      {user.isEmailVerified ? (
                        <Button
                          size="sm"
                          variant="outline"
                          className="text-red-500 hover:bg-red-50"
                          onClick={() => updateMutation.mutate({ id: user.id, updates: { suspended: true } })}
                        >
                          Suspend
                        </Button>
                      ) : (
                        <Button
                          size="sm"
                          variant="outline"
                          onClick={() => updateMutation.mutate({ id: user.id, updates: { isEmailVerified: true } })}
                        >
                          Verify
                        </Button>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {(data?.totalPages ?? 1) > 1 && (
        <div className="flex justify-center mt-6">
          <Pagination page={page} totalPages={data!.totalPages} onPageChange={setPage} />
        </div>
      )}
    </div>
  );
}
