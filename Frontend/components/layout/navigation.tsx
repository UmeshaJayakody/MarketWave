'use client';

import Link from 'next/link';
import { usePathname, useRouter } from 'next/navigation';
import { cn } from '@/lib/utils/cn';
import { useAuthStore } from '@/lib/store/auth-store';
import { Avatar } from '@/components/ui/avatar';
import {
  Car, Store, BookOpen, Bell, ChevronDown, Menu, X,
  LayoutDashboard, ListOrdered, Heart, MessageSquare,
  Wrench, ClipboardList, ShoppingBag, LogOut, Settings,
  User, PlusCircle, ShieldCheck, Search,
} from 'lucide-react';
import { useState, useRef, useEffect } from 'react';

const publicLinks = [
  { name: 'Vehicles', href: '/vehicles', icon: Car },
  { name: 'Stores', href: '/stores', icon: Store },
  { name: 'Blog', href: '/blog', icon: BookOpen },
];

export function Navigation() {
  const pathname = usePathname();
  const router = useRouter();
  const { user, isAuthenticated, logout } = useAuthStore();
  const [mobileOpen, setMobileOpen] = useState(false);
  const [userMenuOpen, setUserMenuOpen] = useState(false);
  const [notifOpen, setNotifOpen] = useState(false);
  const userMenuRef = useRef<HTMLDivElement>(null);
  const notifRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    function onClickOutside(e: MouseEvent) {
      if (userMenuRef.current && !userMenuRef.current.contains(e.target as Node)) setUserMenuOpen(false);
      if (notifRef.current && !notifRef.current.contains(e.target as Node)) setNotifOpen(false);
    }
    document.addEventListener('mousedown', onClickOutside);
    return () => document.removeEventListener('mousedown', onClickOutside);
  }, []);

  useEffect(() => { setMobileOpen(false); }, [pathname]);

  function handleLogout() {
    logout();
    router.push('/');
    setUserMenuOpen(false);
  }

  const isActive = (href: string) =>
    pathname === href || (href !== '/' && pathname.startsWith(href + '/'));

  const isSeller = user?.role === 'SELLER' || user?.role === 'ADMIN';

  return (
    <header className="glass-nav sticky top-0 z-40">
      <div className="container">
        <div className="flex items-center h-16 gap-6">
          {/* Logo */}
          <Link href="/" className="flex items-center gap-2.5 shrink-0">
            <div className="w-8 h-8 bg-[#1a56db] rounded-[8px] flex items-center justify-center">
              <Car className="w-4.5 h-4.5 text-white" style={{ width: 18, height: 18 }} />
            </div>
            <span className="text-[15px] font-bold text-[#0f172a] tracking-tight">MarketWave</span>
          </Link>

          {/* Desktop Nav */}
          <nav className="hidden md:flex items-center gap-1 flex-1">
            {publicLinks.map((link) => (
              <Link
                key={link.href}
                href={link.href}
                className={cn(
                  'flex items-center gap-1.5 px-3 py-2 rounded-[8px] text-sm font-medium transition-colors',
                  isActive(link.href)
                    ? 'bg-[#e8f0fe] text-[#1a56db]'
                    : 'text-[#374151] hover:bg-black/[0.04] hover:text-[#0f172a]'
                )}
              >
                <link.icon className="w-4 h-4" />
                {link.name}
              </Link>
            ))}
          </nav>

          {/* Right Section */}
          <div className="hidden md:flex items-center gap-2 ml-auto">
            {isAuthenticated && user ? (
              <>
                {/* Post Ad button */}
                <Link
                  href="/seller/ads/create"
                  className="flex items-center gap-1.5 h-9 px-3.5 rounded-[8px] text-sm font-medium bg-[#1a56db] text-white hover:bg-[#1648c0] transition-colors"
                >
                  <PlusCircle className="w-4 h-4" />
                  Post Ad
                </Link>

                {/* Notifications */}
                <div ref={notifRef} className="relative">
                  <button
                    onClick={() => setNotifOpen(!notifOpen)}
                    className="relative w-9 h-9 flex items-center justify-center rounded-[8px] text-[#6b7280] hover:bg-black/[0.04] hover:text-[#0f172a] transition-colors"
                  >
                    <Bell className="w-5 h-5" />
                    <span className="absolute top-1.5 right-1.5 w-2 h-2 bg-red-500 rounded-full border-2 border-white" />
                  </button>
                  {notifOpen && (
                    <div className="absolute right-0 top-11 w-80 glass-card border border-black/[0.08] py-1 z-50">
                      <div className="px-4 py-3 border-b border-black/[0.06]">
                        <p className="text-sm font-semibold text-[#0f172a]">Notifications</p>
                      </div>
                      <div className="px-4 py-6 text-center">
                        <Bell className="w-8 h-8 text-[#9ca3af] mx-auto mb-2" />
                        <p className="text-sm text-[#6b7280]">No new notifications</p>
                      </div>
                      <div className="px-4 py-2 border-t border-black/[0.06]">
                        <Link href="/my/notifications" className="text-xs text-[#1a56db] font-medium hover:underline">
                          View all notifications
                        </Link>
                      </div>
                    </div>
                  )}
                </div>

                {/* User Menu */}
                <div ref={userMenuRef} className="relative">
                  <button
                    onClick={() => setUserMenuOpen(!userMenuOpen)}
                    className="flex items-center gap-2 pl-1 pr-2 py-1 rounded-[10px] hover:bg-black/[0.04] transition-colors"
                  >
                    <Avatar src={user.avatarUrl} name={`${user.firstName} ${user.lastName}`} size="sm" />
                    <span className="text-sm font-medium text-[#374151] hidden lg:block max-w-[100px] truncate">
                      {user.firstName}
                    </span>
                    <ChevronDown className="w-3.5 h-3.5 text-[#9ca3af]" />
                  </button>

                  {userMenuOpen && (
                    <div className="absolute right-0 top-12 w-56 glass-card border border-black/[0.08] py-1.5 z-50">
                      <div className="px-3 py-2 mb-1">
                        <p className="text-sm font-semibold text-[#0f172a]">
                          {user.firstName} {user.lastName}
                        </p>
                        <p className="text-xs text-[#6b7280] truncate">{user.email}</p>
                      </div>
                      <div className="border-t border-black/[0.06] pt-1.5">
                        <UserMenuItem href="/my/profile" icon={User} label="My Profile" onClick={() => setUserMenuOpen(false)} />
                        <UserMenuItem href="/my/saved" icon={Heart} label="Saved Ads" onClick={() => setUserMenuOpen(false)} />
                        <UserMenuItem href="/my/chats" icon={MessageSquare} label="Messages" onClick={() => setUserMenuOpen(false)} />
                        <UserMenuItem href="/my/garage" icon={Wrench} label="My Garage" onClick={() => setUserMenuOpen(false)} />
                        <UserMenuItem href="/my/preorders" icon={ShoppingBag} label="My Preorders" onClick={() => setUserMenuOpen(false)} />
                        <UserMenuItem href="/my/order-requests" icon={ClipboardList} label="Order Requests" onClick={() => setUserMenuOpen(false)} />
                      </div>
                      {isSeller && (
                        <div className="border-t border-black/[0.06] pt-1.5">
                          <UserMenuItem href="/seller/dashboard" icon={LayoutDashboard} label="Seller Dashboard" onClick={() => setUserMenuOpen(false)} />
                          <UserMenuItem href="/seller/ads" icon={ListOrdered} label="My Ads" onClick={() => setUserMenuOpen(false)} />
                          <UserMenuItem href="/seller/store" icon={Store} label="My Store" onClick={() => setUserMenuOpen(false)} />
                          <UserMenuItem href="/seller/preorders" icon={ShoppingBag} label="Preorder Inbox" onClick={() => setUserMenuOpen(false)} />
                        </div>
                      )}
                      {user.role === 'ADMIN' && (
                        <div className="border-t border-black/[0.06] pt-1.5">
                          <UserMenuItem href="/admin" icon={ShieldCheck} label="Admin Panel" onClick={() => setUserMenuOpen(false)} />
                        </div>
                      )}
                      <div className="border-t border-black/[0.06] pt-1.5">
                        <UserMenuItem href="/my/settings" icon={Settings} label="Settings" onClick={() => setUserMenuOpen(false)} />
                        <button
                          onClick={handleLogout}
                          className="w-full flex items-center gap-2.5 px-3 py-2 text-sm text-red-600 hover:bg-red-50 transition-colors rounded-[6px] mx-1"
                          style={{ width: 'calc(100% - 8px)' }}
                        >
                          <LogOut className="w-4 h-4" />
                          Sign Out
                        </button>
                      </div>
                    </div>
                  )}
                </div>
              </>
            ) : (
              <>
                <Link
                  href="/login"
                  className="h-9 px-4 text-sm font-medium text-[#374151] hover:text-[#0f172a] hover:bg-black/[0.04] rounded-[8px] flex items-center transition-colors"
                >
                  Sign In
                </Link>
                <Link
                  href="/register"
                  className="h-9 px-4 text-sm font-medium bg-[#1a56db] text-white rounded-[8px] flex items-center hover:bg-[#1648c0] transition-colors"
                >
                  Get Started
                </Link>
              </>
            )}
          </div>

          {/* Mobile menu button */}
          <button
            className="md:hidden ml-auto w-9 h-9 flex items-center justify-center rounded-[8px] text-[#374151] hover:bg-black/[0.04] transition-colors"
            onClick={() => setMobileOpen(!mobileOpen)}
            aria-label="Toggle menu"
          >
            {mobileOpen ? <X className="w-5 h-5" /> : <Menu className="w-5 h-5" />}
          </button>
        </div>
      </div>

      {/* Mobile Nav */}
      {mobileOpen && (
        <div className="md:hidden border-t border-black/[0.06] bg-white/95 backdrop-blur-md">
          <div className="container py-3 space-y-0.5">
            {publicLinks.map((link) => (
              <Link
                key={link.href}
                href={link.href}
                className={cn(
                  'flex items-center gap-2.5 px-3 py-2.5 rounded-[8px] text-sm font-medium',
                  isActive(link.href)
                    ? 'bg-[#e8f0fe] text-[#1a56db]'
                    : 'text-[#374151] hover:bg-black/[0.04]'
                )}
              >
                <link.icon className="w-4 h-4" />
                {link.name}
              </Link>
            ))}
            {isAuthenticated ? (
              <>
                <div className="border-t border-black/[0.06] pt-2 mt-2 space-y-0.5">
                  <Link href="/seller/ads/create" className="flex items-center gap-2.5 px-3 py-2.5 rounded-[8px] text-sm font-medium text-[#1a56db]">
                    <PlusCircle className="w-4 h-4" />
                    Post an Ad
                  </Link>
                  <Link href="/seller/dashboard" className="flex items-center gap-2.5 px-3 py-2.5 rounded-[8px] text-sm font-medium text-[#374151] hover:bg-black/[0.04]">
                    <LayoutDashboard className="w-4 h-4" />
                    Dashboard
                  </Link>
                  <Link href="/my/profile" className="flex items-center gap-2.5 px-3 py-2.5 rounded-[8px] text-sm font-medium text-[#374151] hover:bg-black/[0.04]">
                    <User className="w-4 h-4" />
                    My Profile
                  </Link>
                  <Link href="/my/chats" className="flex items-center gap-2.5 px-3 py-2.5 rounded-[8px] text-sm font-medium text-[#374151] hover:bg-black/[0.04]">
                    <MessageSquare className="w-4 h-4" />
                    Messages
                  </Link>
                </div>
                <div className="border-t border-black/[0.06] pt-2 mt-2">
                  <button
                    onClick={handleLogout}
                    className="w-full flex items-center gap-2.5 px-3 py-2.5 rounded-[8px] text-sm font-medium text-red-600 hover:bg-red-50"
                  >
                    <LogOut className="w-4 h-4" />
                    Sign Out
                  </button>
                </div>
              </>
            ) : (
              <div className="border-t border-black/[0.06] pt-2 mt-2 flex flex-col gap-2">
                <Link href="/login" className="px-3 py-2.5 text-sm font-medium text-center rounded-[8px] border border-black/[0.10] text-[#374151] hover:bg-black/[0.04]">
                  Sign In
                </Link>
                <Link href="/register" className="px-3 py-2.5 text-sm font-medium text-center rounded-[8px] bg-[#1a56db] text-white hover:bg-[#1648c0]">
                  Get Started
                </Link>
              </div>
            )}
          </div>
        </div>
      )}
    </header>
  );
}

function UserMenuItem({
  href, icon: Icon, label, onClick,
}: {
  href: string; icon: React.ElementType; label: string; onClick: () => void;
}) {
  return (
    <Link
      href={href}
      onClick={onClick}
      className="flex items-center gap-2.5 px-3 py-2 text-sm text-[#374151] hover:bg-black/[0.04] rounded-[6px] mx-1 transition-colors"
      style={{ display: 'flex' }}
    >
      <Icon className="w-4 h-4 text-[#6b7280]" />
      {label}
    </Link>
  );
}
