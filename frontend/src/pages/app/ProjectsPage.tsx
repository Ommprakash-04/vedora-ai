import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Edit2, Film, FolderKanban, Plus, Search, Trash2 } from 'lucide-react';
import { AppShell } from '../../components/AppShell';
import { StatusBadge } from '../../components/StatusBadge';
import { CardSkeleton } from '../../components/Skeleton';
import { EmptyState } from '../../components/EmptyState';
import { ConfirmModal } from '../../components/ConfirmModal';
import { useToast } from '../../context/ToastContext';
import { apiRequest } from '../../lib/apiClient';
import type { PageResponse, Project } from '../../types/api';

export const ProjectsPage: React.FC = () => {
  const { showToast } = useToast();
  const [projects, setProjects] = useState<Project[]>([]);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState('');
  const [typeFilter, setTypeFilter] = useState('ALL');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [sortBy, setSortBy] = useState('createdAt');
  const [sortDir, setSortDir] = useState('desc');

  const [renaming, setRenaming] = useState<Project | null>(null);
  const [renameValue, setRenameValue] = useState('');
  const [deleting, setDeleting] = useState<Project | null>(null);
  const [actionLoading, setActionLoading] = useState(false);

  const loadProjects = useCallback(async () => {
    setLoading(true);
    try {
      const params = new URLSearchParams({
        page: '0',
        size: '24',
        sortBy,
        sortDir,
      });
      if (search.trim()) params.set('search', search.trim());
      if (typeFilter !== 'ALL') params.set('type', typeFilter);
      if (statusFilter !== 'ALL') params.set('status', statusFilter);

      const res = await apiRequest<PageResponse<Project>>(`/projects?${params.toString()}`);
      setProjects(res.data.items);
    } catch (err) {
      showToast('error', 'Failed to load projects', err instanceof Error ? err.message : undefined);
    } finally {
      setLoading(false);
    }
  }, [search, typeFilter, statusFilter, sortBy, sortDir, showToast]);

  useEffect(() => {
    loadProjects();
  }, [loadProjects]);

  const handleRename = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!renaming || renameValue.trim().length < 2) return;
    setActionLoading(true);
    try {
      await apiRequest(`/projects/${renaming.id}`, {
        method: 'PATCH',
        body: JSON.stringify({ title: renameValue.trim() }),
      });
      showToast('success', 'Project renamed');
      setRenaming(null);
      loadProjects();
    } catch (err) {
      showToast('error', 'Rename failed', err instanceof Error ? err.message : undefined);
    } finally {
      setActionLoading(false);
    }
  };

  const handleDelete = async () => {
    if (!deleting) return;
    setActionLoading(true);
    try {
      await apiRequest(`/projects/${deleting.id}`, { method: 'DELETE' });
      showToast('success', 'Project deleted');
      setDeleting(null);
      loadProjects();
    } catch (err) {
      showToast('error', 'Delete failed', err instanceof Error ? err.message : undefined);
    } finally {
      setActionLoading(false);
    }
  };

  return (
    <AppShell title="My Projects" subtitle="Manage, preview, rename, and download your video creations.">
      {/* Toolbar */}
      <div className="vidora-card mb-6 flex flex-col gap-3 rounded-2xl p-4 md:flex-row md:items-center md:justify-between">
        <div className="relative flex-1">
          <Search className="absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-[#A1A1AA]" />
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search projects by title..."
            className="w-full rounded-xl border border-white/10 bg-[#09090F] py-2 pl-10 pr-3 text-sm text-[#F8FAFC] focus:border-[#C084FC] focus:outline-none"
          />
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <select
            value={typeFilter}
            onChange={(e) => setTypeFilter(e.target.value)}
            className="rounded-xl border border-white/10 bg-[#09090F] px-3 py-2 text-xs text-[#F8FAFC]"
          >
            <option value="ALL">All Modes</option>
            <option value="TEXT_TO_VIDEO">Text-to-Video</option>
            <option value="IMAGE_TO_VIDEO">Image-to-Video</option>
          </select>

          <select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="rounded-xl border border-white/10 bg-[#09090F] px-3 py-2 text-xs text-[#F8FAFC]"
          >
            <option value="ALL">All Statuses</option>
            <option value="COMPLETED">Completed</option>
            <option value="PROCESSING">Processing</option>
            <option value="QUEUED">Queued</option>
            <option value="FAILED">Failed</option>
          </select>

          <select
            value={`${sortBy}:${sortDir}`}
            onChange={(e) => {
              const [sb, sd] = e.target.value.split(':');
              setSortBy(sb);
              setSortDir(sd);
            }}
            className="rounded-xl border border-white/10 bg-[#09090F] px-3 py-2 text-xs text-[#F8FAFC]"
          >
            <option value="createdAt:desc">Newest First</option>
            <option value="createdAt:asc">Oldest First</option>
            <option value="title:asc">Title A–Z</option>
          </select>

          <Link
            to="/studio/text-to-video"
            className="vidora-btn-primary inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold"
          >
            <Plus className="h-3.5 w-3.5" /> New Video
          </Link>
        </div>
      </div>

      {loading ? (
        <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
          <CardSkeleton />
          <CardSkeleton />
          <CardSkeleton />
        </div>
      ) : projects.length === 0 ? (
        <EmptyState
          icon={FolderKanban}
          title="No matching projects"
          description="Create a new Text-to-Video or Image-to-Video project to see it organized here."
          actionLabel="Open Video Studio"
          actionTo="/studio/text-to-video"
        />
      ) : (
        <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
          {projects.map((p) => (
            <div key={p.id} className="vidora-card vidora-card-hover flex flex-col justify-between rounded-2xl p-5">
              <div>
                <div className="flex items-center justify-between gap-2">
                  <span className="rounded-lg bg-white/5 px-2.5 py-1 font-mono text-[10px] text-[#A1A1AA]">
                    {p.projectType.replaceAll('_', ' ')}
                  </span>
                  <StatusBadge status={p.latestStatus} />
                </div>

                <Link to={`/projects/${p.id}`} className="mt-4 block">
                  <div className="flex h-32 items-center justify-center rounded-xl border border-white/5 bg-[#09090F]">
                    <Film className="h-8 w-8 text-[#9333EA]" />
                  </div>
                  <h3 className="mt-3 truncate font-display text-lg font-semibold text-[#F8FAFC] hover:text-[#C084FC]">
                    {p.title}
                  </h3>
                </Link>
                <p className="mt-1 text-xs text-[#A1A1AA]">Updated {new Date(p.updatedAt).toLocaleString()}</p>
              </div>

              <div className="mt-4 flex items-center justify-between border-t border-white/10 pt-3">
                <Link to={`/projects/${p.id}`} className="text-xs font-semibold text-[#C084FC] hover:underline">
                  Open Details
                </Link>
                <div className="flex items-center gap-1.5">
                  <button
                    onClick={() => {
                      setRenaming(p);
                      setRenameValue(p.title);
                    }}
                    aria-label="Rename project"
                    className="rounded-lg p-1.5 text-[#A1A1AA] hover:bg-white/5 hover:text-[#F8FAFC]"
                  >
                    <Edit2 className="h-3.5 w-3.5" />
                  </button>
                  <button
                    onClick={() => setDeleting(p)}
                    aria-label="Delete project"
                    className="rounded-lg p-1.5 text-[#A1A1AA] hover:bg-rose-500/10 hover:text-rose-400"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                  </button>
                </div>
              </div>
            </div>
          ))}
        </div>
      )}

      {/* Rename Modal */}
      {renaming && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4 backdrop-blur-sm">
          <form onSubmit={handleRename} className="vidora-card w-full max-w-md rounded-2xl p-6">
            <h3 className="font-display text-lg font-semibold">Rename Project</h3>
            <input
              type="text"
              required
              minLength={2}
              maxLength={160}
              value={renameValue}
              onChange={(e) => setRenameValue(e.target.value)}
              className="mt-4 w-full rounded-xl border border-white/10 bg-[#09090F] px-3.5 py-2.5 text-sm text-[#F8FAFC] focus:border-[#C084FC] focus:outline-none"
            />
            <div className="mt-5 flex justify-end gap-3">
              <button
                type="button"
                onClick={() => setRenaming(null)}
                className="rounded-xl border border-white/10 px-4 py-2 text-xs font-medium"
              >
                Cancel
              </button>
              <button
                type="submit"
                disabled={actionLoading}
                className="vidora-btn-primary rounded-xl px-4 py-2 text-xs font-semibold"
              >
                Save Name
              </button>
            </div>
          </form>
        </div>
      )}

      <ConfirmModal
        open={Boolean(deleting)}
        title="Delete Project?"
        message={`This permanently removes "${deleting?.title}" and all generated videos from private storage.`}
        confirmLabel="Delete Project"
        destructive
        loading={actionLoading}
        onConfirm={handleDelete}
        onCancel={() => setDeleting(null)}
      />
    </AppShell>
  );
};
