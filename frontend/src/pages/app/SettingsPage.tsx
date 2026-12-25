import React, { useEffect, useState } from 'react';
import { CheckCircle2, Save, Shield, User } from 'lucide-react';
import { AppShell } from '../../components/AppShell';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import { apiRequest } from '../../lib/apiClient';
import type { PageResponse, QuotaSummary, UsageRecord } from '../../types/api';

export const SettingsPage: React.FC = () => {
  const { profile, refreshMe } = useAuth();
  const { showToast } = useToast();

  const [fullName, setFullName] = useState(profile?.fullName || '');
  const [saving, setSaving] = useState(false);
  const [usageQuota, setUsageQuota] = useState<QuotaSummary | null>(null);
  const [records, setRecords] = useState<UsageRecord[]>([]);

  useEffect(() => {
    setFullName(profile?.fullName || '');
  }, [profile]);

  useEffect(() => {
    apiRequest<{ quota: QuotaSummary; records: PageResponse<UsageRecord> }>('/usage?page=0&size=20')
      .then((res) => {
        setUsageQuota(res.data.quota);
        setRecords(res.data.records.items);
      })
      .catch(() => {});
  }, []);

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    try {
      await apiRequest('/profile', {
        method: 'PATCH',
        body: JSON.stringify({ fullName }),
      });
      await refreshMe();
      showToast('success', 'Profile saved');
    } catch (err) {
      showToast('error', 'Failed to update profile', err instanceof Error ? err.message : undefined);
    } finally {
      setSaving(false);
    }
  };

  return (
    <AppShell title="Profile & Usage" subtitle="Manage your creator profile and audit daily quota consumption.">
      <div className="grid gap-6 lg:grid-cols-3">
        <form onSubmit={handleSave} className="vidora-card space-y-4 rounded-3xl p-6">
          <div className="flex items-center gap-3">
            <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-[#9333EA]/20 text-[#C084FC]">
              <User className="h-5 w-5" />
            </div>
            <div>
              <h2 className="font-display text-lg font-semibold">Creator Profile</h2>
              <p className="text-xs text-[#A1A1AA]">{profile?.email}</p>
            </div>
          </div>

          <div>
            <label className="mb-1.5 block text-xs font-medium text-[#A1A1AA]">Full Name</label>
            <input
              type="text"
              required
              minLength={1}
              maxLength={120}
              value={fullName}
              onChange={(e) => setFullName(e.target.value)}
              className="w-full rounded-xl border border-white/10 bg-[#09090F] px-3.5 py-2.5 text-sm text-[#F8FAFC] focus:border-[#C084FC] focus:outline-none"
            />
          </div>

          <div className="flex items-center justify-between rounded-xl border border-white/10 bg-[#09090F] px-3.5 py-2.5 text-xs">
            <span className="flex items-center gap-1.5 text-[#A1A1AA]">
              <Shield className="h-3.5 w-3.5 text-[#C084FC]" /> Role
            </span>
            <span className="font-mono font-semibold text-[#F8FAFC]">{profile?.role}</span>
          </div>

          <div className="flex items-center justify-between rounded-xl border border-white/10 bg-[#09090F] px-3.5 py-2.5 text-xs">
            <span className="text-[#A1A1AA]">Email Verified</span>
            <span className="inline-flex items-center gap-1 font-semibold text-emerald-400">
              <CheckCircle2 className="h-3.5 w-3.5" />
              {profile?.emailVerified ? 'Verified' : 'Pending'}
            </span>
          </div>

          <button
            type="submit"
            disabled={saving}
            className="vidora-btn-primary inline-flex w-full items-center justify-center gap-2 rounded-xl px-4 py-2.5 text-sm font-semibold"
          >
            <Save className="h-4 w-4" />
            {saving ? 'Saving...' : 'Save Changes'}
          </button>
        </form>

        <div className="vidora-card rounded-3xl p-6 lg:col-span-2">
          <h2 className="font-display text-lg font-semibold">Quota Allocation &amp; Usage Ledger</h2>
          {usageQuota && (
            <div className="mt-4 grid gap-3 sm:grid-cols-3">
              <div className="rounded-xl border border-white/10 bg-[#09090F] p-3.5">
                <p className="text-xs text-[#A1A1AA]">Daily T2V</p>
                <p className="mt-1 font-display text-xl font-bold">
                  {usageQuota.dailyT2vUsed} / {usageQuota.dailyT2vLimit}
                </p>
              </div>
              <div className="rounded-xl border border-white/10 bg-[#09090F] p-3.5">
                <p className="text-xs text-[#A1A1AA]">Daily I2V</p>
                <p className="mt-1 font-display text-xl font-bold">
                  {usageQuota.dailyI2vUsed} / {usageQuota.dailyI2vLimit}
                </p>
              </div>
              <div className="rounded-xl border border-white/10 bg-[#09090F] p-3.5">
                <p className="text-xs text-[#A1A1AA]">Storage Used</p>
                <p className="mt-1 font-display text-xl font-bold">
                  {(usageQuota.usedStorageBytes / (1024 * 1024)).toFixed(1)} MB
                </p>
              </div>
            </div>
          )}

          <div className="mt-5 overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="border-b border-white/10 uppercase text-[#A1A1AA]">
                <tr>
                  <th className="py-2.5 pr-3">Event Type</th>
                  <th className="py-2.5 pr-3">Units</th>
                  <th className="py-2.5 pr-3">Storage Delta</th>
                  <th className="py-2.5">Date</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-white/5">
                {records.length === 0 ? (
                  <tr>
                    <td colSpan={4} className="py-6 text-center text-[#A1A1AA]">
                      No usage records recorded yet.
                    </td>
                  </tr>
                ) : (
                  records.map((r) => (
                    <tr key={r.id}>
                      <td className="py-2.5 pr-3 font-mono text-[#F8FAFC]">{r.usageType}</td>
                      <td className="py-2.5 pr-3 text-[#C084FC]">{r.units}</td>
                      <td className="py-2.5 pr-3 text-[#A1A1AA]">
                        {r.bytesDelta === 0 ? '—' : `${(r.bytesDelta / 1024).toFixed(1)} KB`}
                      </td>
                      <td className="py-2.5 text-[#A1A1AA]">{new Date(r.createdAt).toLocaleString()}</td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </AppShell>
  );
};
