import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Activity,
  ArrowRight,
  Clock,
  Film,
  FolderPlus,
  HardDrive,
  ImagePlus,
  Sparkles,
  Zap,
} from 'lucide-react';
import { AppShell } from '../../components/AppShell';
import { CardSkeleton } from '../../components/Skeleton';
import { EmptyState } from '../../components/EmptyState';
import { StatusBadge } from '../../components/StatusBadge';
import { useAuth } from '../../context/AuthContext';
import { apiRequest } from '../../lib/apiClient';
import type { GenerationJob, PageResponse, Project } from '../../types/api';

export const DashboardPage: React.FC = () => {
  const { profile, quota, refreshMe } = useAuth();
  const [projects, setProjects] = useState<Project[]>([]);
  const [jobs, setJobs] = useState<GenerationJob[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    refreshMe();
    Promise.all([
      apiRequest<PageResponse<Project>>('/projects?page=0&size=4&sortBy=updatedAt&sortDir=desc'),
      apiRequest<PageResponse<GenerationJob>>('/jobs?page=0&size=6'),
    ])
      .then(([projRes, jobRes]) => {
        setProjects(projRes.data.items);
        setJobs(jobRes.data.items);
      })
      .catch(() => {})
      .finally(() => setLoading(false));
  }, [refreshMe]);

  const storageMb = quota ? (quota.usedStorageBytes / (1024 * 1024)).toFixed(1) : '0';
  const maxStorageMb = quota ? Math.round(quota.maxStorageBytes / (1024 * 1024)) : 500;

  return (
    <AppShell
      title={`Welcome back, ${profile?.fullName || 'Creator'}`}
      subtitle="Create. Imagine. Animate. Monitor your projects, quotas, and render queue."
    >
      {/* Hero Actions */}
      <div className="vidora-card relative overflow-hidden rounded-3xl p-6 sm:p-8">
        <div className="flex flex-col justify-between gap-6 lg:flex-row lg:items-center">
          <div>
            <span className="inline-flex items-center gap-1.5 rounded-full bg-[#9333EA]/20 px-3 py-1 text-xs font-semibold text-[#C084FC]">
              <Sparkles className="h-3.5 w-3.5" /> VIDORA Studio Ready
            </span>
            <h2 className="mt-3 font-display text-2xl font-bold text-[#F8FAFC] sm:text-3xl">
              Bring Your Next Scene to Life
            </h2>
            <p className="mt-1.5 max-w-xl text-sm text-[#A1A1AA]">
              Start a Text-to-Video prompt or animate an existing image with real-time FFmpeg mastering.
            </p>
          </div>

          <div className="flex flex-wrap gap-3">
            <Link
              to="/studio/text-to-video"
              className="vidora-btn-primary inline-flex items-center gap-2 rounded-xl px-5 py-3 text-sm font-semibold"
            >
              <Sparkles className="h-4 w-4" />
              Text-to-Video
            </Link>
            <Link
              to="/studio/image-to-video"
              className="inline-flex items-center gap-2 rounded-xl border border-[#C084FC]/30 bg-[#09090F] px-5 py-3 text-sm font-semibold text-[#F8FAFC] hover:border-[#C084FC]"
            >
              <ImagePlus className="h-4 w-4 text-[#C084FC]" />
              Image-to-Video
            </Link>
          </div>
        </div>
      </div>

      {/* Quota Cards */}
      <div className="mt-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <div className="vidora-card rounded-2xl p-5">
          <div className="flex items-center justify-between text-xs text-[#A1A1AA]">
            <span>Text-to-Video Today</span>
            <Sparkles className="h-4 w-4 text-[#C084FC]" />
          </div>
          <p className="mt-2 font-display text-2xl font-bold">
            {quota?.dailyT2vUsed ?? 0} <span className="text-sm font-normal text-[#A1A1AA]">/ {quota?.dailyT2vLimit ?? 5}</span>
          </p>
        </div>

        <div className="vidora-card rounded-2xl p-5">
          <div className="flex items-center justify-between text-xs text-[#A1A1AA]">
            <span>Image-to-Video Today</span>
            <ImagePlus className="h-4 w-4 text-[#C084FC]" />
          </div>
          <p className="mt-2 font-display text-2xl font-bold">
            {quota?.dailyI2vUsed ?? 0} <span className="text-sm font-normal text-[#A1A1AA]">/ {quota?.dailyI2vLimit ?? 5}</span>
          </p>
        </div>

        <div className="vidora-card rounded-2xl p-5">
          <div className="flex items-center justify-between text-xs text-[#A1A1AA]">
            <span>Active Concurrent Jobs</span>
            <Zap className="h-4 w-4 text-amber-400" />
          </div>
          <p className="mt-2 font-display text-2xl font-bold">
            {quota?.activeConcurrentJobs ?? 0}{' '}
            <span className="text-sm font-normal text-[#A1A1AA]">/ {quota?.maxConcurrentJobs ?? 2}</span>
          </p>
        </div>

        <div className="vidora-card rounded-2xl p-5">
          <div className="flex items-center justify-between text-xs text-[#A1A1AA]">
            <span>Private Storage</span>
            <HardDrive className="h-4 w-4 text-emerald-400" />
          </div>
          <p className="mt-2 font-display text-2xl font-bold">
            {storageMb} <span className="text-sm font-normal text-[#A1A1AA]">/ {maxStorageMb} MB</span>
          </p>
        </div>
      </div>

      {/* Recent Projects */}
      <section className="mt-8">
        <div className="mb-4 flex items-center justify-between">
          <h3 className="font-display text-lg font-semibold">Recent Projects</h3>
          <Link to="/projects" className="inline-flex items-center gap-1 text-xs font-semibold text-[#C084FC] hover:underline">
            View all <ArrowRight className="h-3.5 w-3.5" />
          </Link>
        </div>

        {loading ? (
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <CardSkeleton />
            <CardSkeleton />
          </div>
        ) : projects.length === 0 ? (
          <EmptyState
            icon={FolderPlus}
            title="No video projects yet"
            description="Launch Text-to-Video or Image-to-Video Studio to render your first project."
            actionLabel="Create First Video"
            actionTo="/studio/text-to-video"
          />
        ) : (
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            {projects.map((proj) => (
              <Link key={proj.id} to={`/projects/${proj.id}`} className="vidora-card vidora-card-hover rounded-2xl p-4">
                <div className="flex items-center justify-between">
                  <span className="rounded-lg bg-white/5 px-2 py-0.5 font-mono text-[10px] text-[#A1A1AA]">
                    {proj.projectType.replaceAll('_', ' ')}
                  </span>
                  <StatusBadge status={proj.latestStatus} />
                </div>
                <h4 className="mt-3 truncate font-display text-base font-semibold text-[#F8FAFC]">{proj.title}</h4>
                <p className="mt-1 flex items-center gap-1 text-xs text-[#A1A1AA]">
                  <Clock className="h-3 w-3" />
                  {new Date(proj.updatedAt).toLocaleDateString()}
                </p>
              </Link>
            ))}
          </div>
        )}
      </section>

      {/* Generation History */}
      <section className="mt-8">
        <h3 className="mb-4 flex items-center gap-2 font-display text-lg font-semibold">
          <Activity className="h-4 w-4 text-[#C084FC]" /> Recent Generation History
        </h3>
        {jobs.length === 0 ? (
          <div className="vidora-card rounded-2xl p-6 text-center text-sm text-[#A1A1AA]">
            Your generation queue history will appear here once you submit your first video job.
          </div>
        ) : (
          <div className="vidora-card overflow-hidden rounded-2xl">
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead className="border-b border-white/10 text-xs uppercase text-[#A1A1AA]">
                  <tr>
                    <th className="px-4 py-3">Prompt</th>
                    <th className="px-4 py-3">Mode</th>
                    <th className="px-4 py-3">Provider</th>
                    <th className="px-4 py-3">Status</th>
                    <th className="px-4 py-3 text-right">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-white/5">
                  {jobs.map((job) => (
                    <tr key={job.id} className="hover:bg-white/[0.02]">
                      <td className="max-w-xs truncate px-4 py-3 font-medium text-[#F8FAFC]">{job.prompt}</td>
                      <td className="px-4 py-3 text-xs text-[#A1A1AA]">{job.jobType.replaceAll('_', ' ')}</td>
                      <td className="px-4 py-3 font-mono text-xs text-[#A1A1AA]">
                        {job.providerId} {job.demoMode ? '(Demo)' : ''}
                      </td>
                      <td className="px-4 py-3">
                        <StatusBadge status={job.status} />
                      </td>
                      <td className="px-4 py-3 text-right">
                        <Link
                          to={`/projects/${job.projectId}`}
                          className="inline-flex items-center gap-1 text-xs font-semibold text-[#C084FC] hover:underline"
                        >
                          <Film className="h-3.5 w-3.5" /> Inspect
                        </Link>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        )}
      </section>
    </AppShell>
  );
};
