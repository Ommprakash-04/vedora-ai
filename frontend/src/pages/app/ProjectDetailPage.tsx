import React, { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, RefreshCw } from 'lucide-react';
import { AppShell } from '../../components/AppShell';
import { StatusBadge } from '../../components/StatusBadge';
import { ProtectedVideoPlayer } from '../../components/ProtectedVideoPlayer';
import { CardSkeleton } from '../../components/Skeleton';
import { useToast } from '../../context/ToastContext';
import { apiRequest } from '../../lib/apiClient';
import type { ProjectDetail } from '../../types/api';

export const ProjectDetailPage: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const { showToast } = useToast();
  const [detail, setDetail] = useState<ProjectDetail | null>(null);
  const [loading, setLoading] = useState(true);

  const load = useCallback(() => {
    if (!id) return;
    setLoading(true);
    apiRequest<ProjectDetail>(`/projects/${id}`)
      .then((res) => setDetail(res.data))
      .catch((err) => showToast('error', 'Failed to load project', err instanceof Error ? err.message : undefined))
      .finally(() => setLoading(false));
  }, [id, showToast]);

  useEffect(() => {
    load();
  }, [load]);

  const handleRetry = async (jobId: string) => {
    try {
      await apiRequest(`/jobs/${jobId}/retry`, { method: 'POST' });
      showToast('info', 'Job re-queued');
      load();
    } catch (err) {
      showToast('error', 'Retry failed', err instanceof Error ? err.message : undefined);
    }
  };

  return (
    <AppShell title={detail?.project.title || 'Project Details'} subtitle="Inspect render jobs, video previews, and downloads.">
      <div className="mb-5 flex items-center justify-between">
        <Link to="/projects" className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#C084FC] hover:underline">
          <ArrowLeft className="h-4 w-4" /> Back to My Projects
        </Link>
        <button
          onClick={load}
          className="inline-flex items-center gap-1.5 rounded-xl border border-white/10 bg-[#171323] px-3.5 py-2 text-xs font-semibold text-[#F8FAFC] hover:border-[#C084FC]/40"
        >
          <RefreshCw className="h-3.5 w-3.5" /> Refresh
        </button>
      </div>

      {loading ? (
        <div className="grid gap-6 lg:grid-cols-2">
          <CardSkeleton />
          <CardSkeleton />
        </div>
      ) : !detail ? (
        <div className="vidora-card rounded-2xl p-8 text-center text-sm text-[#A1A1AA]">Project not found.</div>
      ) : (
        <div className="space-y-8">
          {/* Generated Videos */}
          {detail.videos.length > 0 && (
            <section className="space-y-4">
              <h2 className="font-display text-lg font-semibold">Rendered Videos</h2>
              <div className="grid gap-6 lg:grid-cols-2">
                {detail.videos.map((v) => (
                  <ProtectedVideoPlayer key={v.id} video={v} />
                ))}
              </div>
            </section>
          )}

          {/* Jobs Table */}
          <section className="space-y-4">
            <h2 className="font-display text-lg font-semibold">Generation Jobs</h2>
            <div className="space-y-3">
              {detail.jobs.map((job) => (
                <div key={job.id} className="vidora-card rounded-2xl p-5">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="flex items-center gap-2.5">
                      <StatusBadge status={job.status} />
                      <span className="font-mono text-xs text-[#A1A1AA]">
                        {job.jobType} • {job.providerId} • {job.aspectRatio} • {job.quality}
                      </span>
                    </div>
                    <span className="text-xs text-[#A1A1AA]">{new Date(job.createdAt).toLocaleString()}</span>
                  </div>
                  <p className="mt-3 text-sm text-[#F8FAFC]">{job.prompt}</p>
                  {job.stageMessage && <p className="mt-1.5 text-xs text-[#C084FC]">{job.stageMessage}</p>}
                  {job.errorMessage && (
                    <div className="mt-2 flex flex-wrap items-center justify-between gap-3 rounded-xl border border-rose-500/30 bg-rose-500/10 p-3 text-xs text-rose-300">
                      <span>{job.errorMessage}</span>
                      <button
                        onClick={() => handleRetry(job.id)}
                        className="rounded-lg bg-rose-600 px-3 py-1.5 font-semibold text-white hover:bg-rose-500"
                      >
                        Retry
                      </button>
                    </div>
                  )}
                </div>
              ))}
            </div>
          </section>
        </div>
      )}
    </AppShell>
  );
};
