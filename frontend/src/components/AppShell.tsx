import React, { useEffect, useState } from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import {
  Bell,
  Film,
  FolderKanban,
  ImagePlus,
  LayoutDashboard,
  LogOut,
  Menu,
  Settings,
  ShieldCheck,
  Sparkles,
  User,
  X,
} from 'lucide-react';
import { BrandLogo } from './BrandLogo';
import { useAuth } from '../context/AuthContext';
import { apiRequest } from '../lib/apiClient';
import type { GenerationJob, PageResponse } from '../types/api';

export const AppShell: React.FC<{ title: string; subtitle?: string; children: React.ReactNode }> = ({
  title,
  subtitle,
  children,
}) => {
  const { profile, quota, isAdmin, signOut } = useAuth();
  const navigate = useNavigate();
  const [mobileNav, setMobileNav] = useState(false);
  const [notifOpen, setNotifOpen] = useState(false);
  const [profileOpen, setProfileOpen] = useState(false);
  const [recentJobs, setRecentJobs] = useState<GenerationJob[]>([]);

  useEffect(() => {
    apiRequest<PageResponse<GenerationJob>>('/jobs?page=0&size=5')
      .then((res) => setRecentJobs(res.data.items))
      .catch(() => {});
  }, []);

  const handleLogout = async () => {
    await signOut();
    navigate('/login');
  };

  const navItems = [
    { to: '/dashboard', label: 'Dashboard', icon: LayoutDashboard },
    { to: '/studio/text-to-video', label: 'Text to Video', icon: Sparkles },
    { to: '/studio/image-to-video', label: 'Image to Video', icon: ImagePlus },
    { to: '/projects', label: 'My Projects', icon: FolderKanban },
    { to: '/settings', label: 'Profile & Usage', icon: Settings },
  ];

  const SidebarContent = () => (
    <div className="flex h-full flex-col justify-between p-4">
      <div>
        <div className="px-2 py-2">
          <BrandLogo to="/dashboard" />
        </div>

        <Link
          to="/studio/text-to-video"
          onClick={() => setMobileNav(false)}
          className="vidora-btn-primary mt-6 flex w-full items-center justify-center gap-2 rounded-xl px-4 py-2.5 text-sm font-semibold"
        >
          <Film className="h-4 w-4" />
          Create New Video
        </Link>

        <nav className="mt-6 space-y-1">
          {navItems.map((item) => {
            const Icon = item.icon;
            return (
              <NavLink
                key={item.to}
                to={item.to}
                onClick={() => setMobileNav(false)}
                className={({ isActive }) =>
                  `flex items-center gap-3 rounded-xl px-3.5 py-2.5 text-sm font-medium transition ${
                    isActive
                      ? 'bg-[#9333EA]/20 text-[#C084FC] border border-[#C084FC]/25'
                      : 'text-[#A1A1AA] hover:bg-white/5 hover:text-[#F8FAFC]'
                  }`
                }
              >
                <Icon className="h-4 w-4" />
                {item.label}
              </NavLink>
            );
          })}

          {isAdmin && (
            <NavLink
              to="/admin"
              onClick={() => setMobileNav(false)}
              className={({ isActive }) =>
                `mt-3 flex items-center gap-3 rounded-xl px-3.5 py-2.5 text-sm font-medium transition ${
                  isActive
                    ? 'bg-amber-500/20 text-amber-300 border border-amber-400/30'
                    : 'text-amber-300/80 hover:bg-amber-500/10 hover:text-amber-200'
                }`
              }
            >
              <ShieldCheck className="h-4 w-4" />
              Admin Console
            </NavLink>
          )}
        </nav>
      </div>

      {quota && (
        <div className="vidora-card rounded-2xl p-4 space-y-2.5">
          <div className="flex items-center justify-between text-xs">
            <span className="font-semibold text-[#F8FAFC]">Daily Free Quota</span>
            <span className="text-[#C084FC]">
              {quota.dailyT2vUsed + quota.dailyI2vUsed}/{quota.dailyT2vLimit + quota.dailyI2vLimit}
            </span>
          </div>
          <div className="h-1.5 overflow-hidden rounded-full bg-white/10">
            <div
              className="h-full rounded-full bg-gradient-to-r from-[#9333EA] to-[#C084FC]"
              style={{
                width: `${Math.min(
                  100,
                  ((quota.dailyT2vUsed + quota.dailyI2vUsed) /
                    Math.max(1, quota.dailyT2vLimit + quota.dailyI2vLimit)) *
                    100
                )}%`,
              }}
            />
          </div>
          <p className="text-[11px] text-[#A1A1AA]">
            T2V {quota.dailyT2vUsed}/{quota.dailyT2vLimit} • I2V {quota.dailyI2vUsed}/{quota.dailyI2vLimit}
          </p>
        </div>
      )}
    </div>
  );

  return (
    <div className="flex min-h-screen bg-[#09090F] text-[#F8FAFC]">
      {/* Desktop Sidebar */}
      <aside className="hidden w-64 shrink-0 border-r border-white/10 bg-[#0D0B14] lg:block">
        <div className="sticky top-0 h-screen">
          <SidebarContent />
        </div>
      </aside>

      {/* Mobile Drawer */}
      {mobileNav && (
        <div className="fixed inset-0 z-50 flex lg:hidden">
          <div className="fixed inset-0 bg-black/70 backdrop-blur-sm" onClick={() => setMobileNav(false)} />
          <aside className="relative z-10 w-72 border-r border-white/10 bg-[#0D0B14]">
            <button
              onClick={() => setMobileNav(false)}
              aria-label="Close sidebar"
              className="absolute right-3 top-3 rounded-lg p-1.5 text-[#A1A1AA] hover:bg-white/5"
            >
              <X className="h-5 w-5" />
            </button>
            <SidebarContent />
          </aside>
        </div>
      )}

      {/* Main Content */}
      <div className="flex min-w-0 flex-1 flex-col">
        <header className="sticky top-0 z-30 flex items-center justify-between border-b border-white/10 bg-[#09090F]/85 px-4 py-3.5 backdrop-blur-xl sm:px-6 lg:px-8">
          <div className="flex items-center gap-3">
            <button
              onClick={() => setMobileNav(true)}
              aria-label="Open menu"
              className="rounded-lg p-2 text-[#A1A1AA] hover:bg-white/5 hover:text-[#F8FAFC] lg:hidden"
            >
              <Menu className="h-5 w-5" />
            </button>
            <div>
              <h1 className="font-display text-lg font-bold text-[#F8FAFC] sm:text-xl">{title}</h1>
              {subtitle && <p className="text-xs text-[#A1A1AA]">{subtitle}</p>}
            </div>
          </div>

          <div className="flex items-center gap-2.5">
            {/* Notifications */}
            <div className="relative">
              <button
                onClick={() => {
                  setNotifOpen((v) => !v);
                  setProfileOpen(false);
                }}
                aria-label="Notifications"
                className="relative rounded-xl border border-white/10 bg-[#171323] p-2 text-[#A1A1AA] hover:text-[#F8FAFC]"
              >
                <Bell className="h-4 w-4" />
                {recentJobs.some((j) => j.status === 'COMPLETED' || j.status === 'FAILED') && (
                  <span className="absolute right-1.5 top-1.5 h-2 w-2 rounded-full bg-[#C084FC]" />
                )}
              </button>
              {notifOpen && (
                <div className="vidora-card absolute right-0 mt-2 w-80 rounded-2xl p-3 shadow-neon-md">
                  <p className="px-2 py-1 text-xs font-semibold uppercase tracking-wider text-[#A1A1AA]">
                    Recent Generation Activity
                  </p>
                  <div className="mt-2 space-y-1.5 max-h-72 overflow-y-auto">
                    {recentJobs.length === 0 ? (
                      <p className="px-2 py-4 text-center text-xs text-[#A1A1AA]">No notifications yet.</p>
                    ) : (
                      recentJobs.map((j) => (
                        <Link
                          key={j.id}
                          to={`/projects/${j.projectId}`}
                          onClick={() => setNotifOpen(false)}
                          className="block rounded-xl p-2.5 text-xs hover:bg-white/5"
                        >
                          <div className="flex items-center justify-between">
                            <span className="font-semibold text-[#F8FAFC]">{j.jobType.replaceAll('_', ' ')}</span>
                            <span className="text-[#C084FC]">{j.status}</span>
                          </div>
                          <p className="mt-0.5 truncate text-[#A1A1AA]">{j.prompt}</p>
                        </Link>
                      ))
                    )}
                  </div>
                </div>
              )}
            </div>

            {/* Profile Dropdown */}
            <div className="relative">
              <button
                onClick={() => {
                  setProfileOpen((v) => !v);
                  setNotifOpen(false);
                }}
                className="flex items-center gap-2 rounded-xl border border-white/10 bg-[#171323] px-3 py-1.5 text-sm hover:border-[#C084FC]/30"
              >
                <div className="flex h-7 w-7 items-center justify-center rounded-lg bg-[#9333EA]/30 text-[#C084FC]">
                  <User className="h-4 w-4" />
                </div>
                <span className="hidden max-w-[130px] truncate text-xs font-medium sm:inline">
                  {profile?.fullName || profile?.email}
                </span>
              </button>
              {profileOpen && (
                <div className="vidora-card absolute right-0 mt-2 w-56 rounded-2xl p-2 shadow-neon-md">
                  <div className="border-b border-white/10 px-3 py-2">
                    <p className="truncate text-xs font-semibold text-[#F8FAFC]">{profile?.fullName}</p>
                    <p className="truncate text-[11px] text-[#A1A1AA]">{profile?.email}</p>
                  </div>
                  <Link
                    to="/settings"
                    onClick={() => setProfileOpen(false)}
                    className="mt-1 flex items-center gap-2 rounded-xl px-3 py-2 text-xs text-[#F8FAFC] hover:bg-white/5"
                  >
                    <Settings className="h-3.5 w-3.5 text-[#C084FC]" />
                    Profile &amp; Quota
                  </Link>
                  <button
                    onClick={handleLogout}
                    className="flex w-full items-center gap-2 rounded-xl px-3 py-2 text-xs text-rose-400 hover:bg-rose-500/10"
                  >
                    <LogOut className="h-3.5 w-3.5" />
                    Sign Out
                  </button>
                </div>
              )}
            </div>
          </div>
        </header>

        <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-6 sm:px-6 lg:px-8">{children}</main>
      </div>
    </div>
  );
};
