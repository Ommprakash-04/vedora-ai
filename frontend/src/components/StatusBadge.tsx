import React from 'react';
import type { JobStatus } from '../types/api';

const STYLES: Record<JobStatus, string> = {
  DRAFT: 'border-zinc-700 bg-zinc-800/70 text-zinc-300',
  QUEUED: 'border-amber-500/30 bg-amber-500/10 text-amber-300',
  PROCESSING: 'border-[#C084FC]/40 bg-[#9333EA]/20 text-[#C084FC]',
  RENDERING: 'border-sky-400/40 bg-sky-500/15 text-sky-300',
  COMPLETED: 'border-emerald-500/30 bg-emerald-500/15 text-emerald-300',
  FAILED: 'border-rose-500/30 bg-rose-500/15 text-rose-300',
  CANCELLED: 'border-zinc-600/40 bg-zinc-700/30 text-zinc-400',
};

export const StatusBadge: React.FC<{ status: JobStatus | string }> = ({ status }) => {
  const cls = STYLES[status as JobStatus] || STYLES.DRAFT;
  return (
    <span className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-xs font-medium ${cls}`}>
      {(status === 'PROCESSING' || status === 'RENDERING' || status === 'QUEUED') && (
        <span className="h-1.5 w-1.5 animate-pulse rounded-full bg-current" />
      )}
      {status}
    </span>
  );
};
