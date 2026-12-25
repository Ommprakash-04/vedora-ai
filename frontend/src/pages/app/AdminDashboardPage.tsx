import React, { useCallback, useEffect, useState } from 'react';
import { Activity, Cpu, HardDrive, Save, Search, ShieldCheck, Users } from 'lucide-react';
import { AppShell } from '../../components/AppShell';
import { StatusBadge } from '../../components/StatusBadge';
import { useToast } from '../../context/ToastContext';
import { apiRequest } from '../../lib/apiClient';
import type {
  AdminAnalytics,
  AdminSetting,
  GenerationJob,
  PageResponse,
  UserProfile,
  UserQuotaRecord,
} from '../../types/api';

export const AdminDashboardPage: React.FC = () => {
  const { showToast } = useToast();
  const [analytics, setAnalytics] = useState<AdminAnalytics | null>(null);
  const [users, setUsers] = useState<UserProfile[]>([]);
  const [userSearch, setUserSearch] = useState('');
  const [jobs, setJobs] = useState<GenerationJob[]>([]);
  const [settings, setSettings] = useState<AdminSetting[]>([]);
  const [settingEdits, setSettingEdits] = useState<Record<string, string>>({});
  const [quotaModal, setQuotaModal] = useState<{ user: UserProfile; quota: UserQuotaRecord } | null>(null);

  const loadAll = useCallback(async () => {
    try {
      const searchParam = userSearch.trim() ? `&search=${encodeURIComponent(userSearch.trim())}` : '';
      const [aRes, uRes, jRes, sRes] = await Promise.all([
        apiRequest<AdminAnalytics>('/admin/analytics'),
        apiRequest<PageResponse<UserProfile>>(`/admin/users?page=0&size=25${searchParam}`),
        apiRequest<PageResponse<GenerationJob>>('/admin/jobs?page=0&size=20'),
        apiRequest<AdminSetting[]>('/admin/settings'),
      ]);
      setAnalytics(aRes.data);
      setUsers(uRes.data.items);
      setJobs(jRes.data.items);
      setSettings(sRes.data);
      const map: Record<string, string> = {};
      sRes.data.forEach((s) => {
        map[s.settingKey] = s.settingValue;
      });
      setSettingEdits(map);
    } catch (err) {
      showToast('error', 'Failed to load admin telemetry', err instanceof Error ? err.message : undefined);
    }
  }, [showToast, userSearch]);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const toggleUserStatus = async (u: UserProfile) => {
    const nextStatus = u.status === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE';
    try {
      await apiRequest(`/admin/users/${u.id}`, {
        method: 'PATCH',
        body: JSON.stringify({ status: nextStatus }),
      });
      showToast('success', `User ${nextStatus.toLowerCase()}`);
      loadAll();
    } catch (err) {
      showToast('error', 'Update failed', err instanceof Error ? err.message : undefined);
    }
  };

  const toggleUserRole = async (u: UserProfile) => {
    const nextRole = u.role === 'ADMIN' ? 'USER' : 'ADMIN';
    try {
      await apiRequest(`/admin/users/${u.id}`, {
        method: 'PATCH',
        body: JSON.stringify({ role: nextRole }),
      });
      showToast('success', `User role set to ${nextRole}`);
      loadAll();
    } catch (err) {
      showToast('error', 'Role update failed', err instanceof Error ? err.message : undefined);
    }
  };

  const openQuotaEditor = async (u: UserProfile) => {
    try {
      const res = await apiRequest<UserQuotaRecord>(`/admin/users/${u.id}/quota`);
      setQuotaModal({ user: u, quota: res.data });
    } catch (err) {
      showToast('error', 'Could not load user quota', err instanceof Error ? err.message : undefined);
    }
  };

  const saveQuota = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!quotaModal) return;
    try {
      await apiRequest(`/admin/users/${quotaModal.user.id}/quota`, {
        method: 'PUT',
        body: JSON.stringify({
          dailyT2vLimit: quotaModal.quota.dailyT2vLimit,
          dailyI2vLimit: quotaModal.quota.dailyI2vLimit,
          maxConcurrentJobs: quotaModal.quota.maxConcurrentJobs,
          maxStorageBytes: quotaModal.quota.maxStorageBytes,
        }),
      });
      showToast('success', 'User quota updated');
      setQuotaModal(null);
    } catch (err) {
      showToast('error', 'Quota update failed', err instanceof Error ? err.message : undefined);
    }
  };

  const saveSetting = async (key: string) => {
    try {
      await apiRequest(`/admin/settings/${key}`, {
        method: 'PUT',
        body: JSON.stringify({ settingValue: settingEdits[key] }),
      });
      showToast('success', `Saved setting ${key}`);
      loadAll();
    } catch (err) {
      showToast('error', 'Failed to save setting', err instanceof Error ? err.message : undefined);
    }
  };

  return (
    <AppShell title="Admin Console" subtitle="Platform telemetry, provider health, user quotas, and global settings.">
      {/* KPI Cards */}
      {analytics && (
        <>
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <div className="vidora-card rounded-2xl p-5">
              <div className="flex items-center justify-between text-xs text-[#A1A1AA]">
                <span>Registered Users</span>
                <Users className="h-4 w-4 text-[#C084FC]" />
              </div>
              <p className="mt-2 font-display text-2xl font-bold">{analytics.totalUsers}</p>
              <p className="mt-1 text-xs text-[#A1A1AA]">{analytics.activeUsersLast7Days} active last 7d</p>
            </div>

            <div className="vidora-card rounded-2xl p-5">
              <div className="flex items-center justify-between text-xs text-[#A1A1AA]">
                <span>Generation Jobs</span>
                <Activity className="h-4 w-4 text-[#C084FC]" />
              </div>
              <p className="mt-2 font-display text-2xl font-bold">{analytics.totalJobs}</p>
              <p className="mt-1 text-xs text-emerald-400">
                {analytics.completedJobs} completed • <span className="text-rose-400">{analytics.failedJobs} failed</span>
              </p>
            </div>

            <div className="vidora-card rounded-2xl p-5">
              <div className="flex items-center justify-between text-xs text-[#A1A1AA]">
                <span>Total Storage Used</span>
                <HardDrive className="h-4 w-4 text-sky-400" />
              </div>
              <p className="mt-2 font-display text-2xl font-bold">
                {(analytics.totalStorageBytesUsed / (1024 * 1024)).toFixed(1)} MB
              </p>
              <p className="mt-1 text-xs text-[#A1A1AA]">{analytics.totalProjects} total projects</p>
            </div>

            <div className="vidora-card rounded-2xl p-5">
              <div className="flex items-center justify-between text-xs text-[#A1A1AA]">
                <span>FFmpeg Worker</span>
                <Cpu className="h-4 w-4 text-amber-400" />
              </div>
              <p className={`mt-2 font-display text-2xl font-bold ${analytics.ffmpegHealthy ? 'text-emerald-400' : 'text-rose-400'}`}>
                {analytics.ffmpegHealthy ? 'HEALTHY' : 'UNAVAILABLE'}
              </p>
              <p className="mt-1 text-xs text-[#A1A1AA]">{analytics.activeQueuedOrProcessingJobs} active in queue</p>
            </div>
          </div>

          {/* Provider Health */}
          <div className="vidora-card mt-6 rounded-2xl p-5">
            <h2 className="flex items-center gap-2 font-display text-base font-semibold">
              <ShieldCheck className="h-4 w-4 text-[#C084FC]" /> AI Provider Health
            </h2>
            <div className="mt-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
              {analytics.providerHealth.map((p) => (
                <div key={p.id} className="rounded-xl border border-white/10 bg-[#09090F] p-3.5 text-xs">
                  <div className="flex items-center justify-between">
                    <span className="font-semibold text-[#F8FAFC]">{p.displayName}</span>
                    <span className={p.healthy ? 'text-emerald-400' : 'text-amber-300'}>
                      {p.healthy ? 'READY' : p.configured ? 'DEGRADED' : 'UNCONFIGURED'}
                    </span>
                  </div>
                  <p className="mt-1 text-[#A1A1AA]">{p.statusMessage}</p>
                </div>
              ))}
            </div>
          </div>
        </>
      )}

      {/* User Management */}
      <div className="vidora-card mt-6 overflow-hidden rounded-2xl p-5">
        <div className="mb-4 flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <h2 className="font-display text-base font-semibold">User &amp; Quota Management</h2>
          <div className="relative w-full sm:w-64">
            <Search className="absolute left-3 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-[#A1A1AA]" />
            <input
              type="text"
              value={userSearch}
              onChange={(e) => setUserSearch(e.target.value)}
              placeholder="Search users by email or name..."
              className="w-full rounded-xl border border-white/10 bg-[#09090F] py-1.5 pl-8 pr-3 text-xs text-[#F8FAFC] focus:border-[#C084FC] focus:outline-none"
            />
          </div>
        </div>
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="border-b border-white/10 uppercase text-[#A1A1AA]">
              <tr>
                <th className="py-2.5 pr-3">Email</th>
                <th className="py-2.5 pr-3">Name</th>
                <th className="py-2.5 pr-3">Role</th>
                <th className="py-2.5 pr-3">Status</th>
                <th className="py-2.5 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-white/5">
              {users.map((u) => (
                <tr key={u.id}>
                  <td className="py-2.5 pr-3 font-medium text-[#F8FAFC]">{u.email}</td>
                  <td className="py-2.5 pr-3 text-[#A1A1AA]">{u.fullName}</td>
                  <td className="py-2.5 pr-3 font-mono text-[#C084FC]">{u.role}</td>
                  <td className="py-2.5 pr-3">
                    <span className={u.status === 'ACTIVE' ? 'text-emerald-400' : 'text-rose-400'}>{u.status}</span>
                  </td>
                  <td className="py-2.5 text-right space-x-2">
                    <button
                      onClick={() => openQuotaEditor(u)}
                      className="rounded-lg border border-white/10 px-2.5 py-1 text-[#F8FAFC] hover:border-[#C084FC]/40"
                    >
                      Edit Quota
                    </button>
                    <button
                      onClick={() => toggleUserRole(u)}
                      className="rounded-lg border border-white/10 px-2.5 py-1 text-[#C084FC] hover:bg-[#9333EA]/15"
                    >
                      {u.role === 'ADMIN' ? 'Make User' : 'Make Admin'}
                    </button>
                    <button
                      onClick={() => toggleUserStatus(u)}
                      className="rounded-lg border border-white/10 px-2.5 py-1 text-amber-300 hover:bg-amber-500/10"
                    >
                      {u.status === 'ACTIVE' ? 'Suspend' : 'Activate'}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {/* Global Settings */}
      <div className="vidora-card mt-6 rounded-2xl p-5">
        <h2 className="mb-4 font-display text-base font-semibold">System Configuration</h2>
        <div className="grid gap-3 md:grid-cols-2">
          {settings.map((s) => (
            <div key={s.settingKey} className="flex items-center gap-2 rounded-xl border border-white/10 bg-[#09090F] p-3">
              <div className="min-w-0 flex-1">
                <p className="font-mono text-xs font-semibold text-[#C084FC]">{s.settingKey}</p>
                <input
                  type="text"
                  value={settingEdits[s.settingKey] ?? ''}
                  onChange={(e) => setSettingEdits((prev) => ({ ...prev, [s.settingKey]: e.target.value }))}
                  className="mt-1 w-full rounded-lg border border-white/10 bg-[#171323] px-2.5 py-1 text-xs text-[#F8FAFC]"
                />
              </div>
              <button
                onClick={() => saveSetting(s.settingKey)}
                className="vidora-btn-primary rounded-lg p-2"
                aria-label={`Save ${s.settingKey}`}
              >
                <Save className="h-3.5 w-3.5" />
              </button>
            </div>
          ))}
        </div>
      </div>

      {/* Recent Platform Jobs */}
      <div className="vidora-card mt-6 overflow-hidden rounded-2xl p-5">
        <h2 className="mb-4 font-display text-base font-semibold">Global Generation Queue</h2>
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="border-b border-white/10 uppercase text-[#A1A1AA]">
              <tr>
                <th className="py-2 pr-3">Job ID</th>
                <th className="py-2 pr-3">Type</th>
                <th className="py-2 pr-3">Provider</th>
                <th className="py-2 pr-3">Status</th>
                <th className="py-2">Created</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-white/5">
              {jobs.map((j) => (
                <tr key={j.id}>
                  <td className="py-2 pr-3 font-mono text-[#A1A1AA]">{j.id.slice(0, 8)}…</td>
                  <td className="py-2 pr-3 text-[#F8FAFC]">{j.jobType}</td>
                  <td className="py-2 pr-3 font-mono text-[#C084FC]">{j.providerId}</td>
                  <td className="py-2 pr-3">
                    <StatusBadge status={j.status} />
                  </td>
                  <td className="py-2 text-[#A1A1AA]">{new Date(j.createdAt).toLocaleString()}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {/* Quota Modal */}
      {quotaModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4 backdrop-blur-sm">
          <form onSubmit={saveQuota} className="vidora-card w-full max-w-md space-y-4 rounded-2xl p-6">
            <h3 className="font-display text-lg font-semibold">Quota for {quotaModal.user.email}</h3>
            <div className="grid grid-cols-2 gap-3 text-xs">
              <label>
                Daily T2V Limit
                <input
                  type="number"
                  min={0}
                  value={quotaModal.quota.dailyT2vLimit}
                  onChange={(e) =>
                    setQuotaModal({
                      ...quotaModal,
                      quota: { ...quotaModal.quota, dailyT2vLimit: Number(e.target.value) },
                    })
                  }
                  className="mt-1 w-full rounded-lg border border-white/10 bg-[#09090F] px-3 py-2 text-[#F8FAFC]"
                />
              </label>
              <label>
                Daily I2V Limit
                <input
                  type="number"
                  min={0}
                  value={quotaModal.quota.dailyI2vLimit}
                  onChange={(e) =>
                    setQuotaModal({
                      ...quotaModal,
                      quota: { ...quotaModal.quota, dailyI2vLimit: Number(e.target.value) },
                    })
                  }
                  className="mt-1 w-full rounded-lg border border-white/10 bg-[#09090F] px-3 py-2 text-[#F8FAFC]"
                />
              </label>
              <label>
                Max Concurrent Jobs
                <input
                  type="number"
                  min={1}
                  value={quotaModal.quota.maxConcurrentJobs}
                  onChange={(e) =>
                    setQuotaModal({
                      ...quotaModal,
                      quota: { ...quotaModal.quota, maxConcurrentJobs: Number(e.target.value) },
                    })
                  }
                  className="mt-1 w-full rounded-lg border border-white/10 bg-[#09090F] px-3 py-2 text-[#F8FAFC]"
                />
              </label>
              <label>
                Max Storage (MB)
                <input
                  type="number"
                  min={10}
                  value={Math.round(quotaModal.quota.maxStorageBytes / (1024 * 1024))}
                  onChange={(e) =>
                    setQuotaModal({
                      ...quotaModal,
                      quota: { ...quotaModal.quota, maxStorageBytes: Number(e.target.value) * 1024 * 1024 },
                    })
                  }
                  className="mt-1 w-full rounded-lg border border-white/10 bg-[#09090F] px-3 py-2 text-[#F8FAFC]"
                />
              </label>
            </div>
            <div className="flex justify-end gap-3 pt-2">
              <button
                type="button"
                onClick={() => setQuotaModal(null)}
                className="rounded-xl border border-white/10 px-4 py-2 text-xs"
              >
                Cancel
              </button>
              <button type="submit" className="vidora-btn-primary rounded-xl px-4 py-2 text-xs font-semibold">
                Save Quotas
              </button>
            </div>
          </form>
        </div>
      )}
    </AppShell>
  );
};
