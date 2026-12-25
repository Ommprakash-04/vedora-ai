import React from 'react';
import { Link } from 'react-router-dom';
import type { LucideIcon } from 'lucide-react';

interface EmptyStateProps {
  icon: LucideIcon;
  title: string;
  description: string;
  actionLabel?: string;
  actionTo?: string;
  onAction?: () => void;
}

export const EmptyState: React.FC<EmptyStateProps> = ({
  icon: Icon,
  title,
  description,
  actionLabel,
  actionTo,
  onAction,
}) => {
  return (
    <div className="vidora-card flex flex-col items-center justify-center rounded-2xl px-6 py-14 text-center">
      <div className="flex h-14 w-14 items-center justify-center rounded-2xl border border-[#C084FC]/25 bg-[#9333EA]/15 text-[#C084FC]">
        <Icon className="h-7 w-7" />
      </div>
      <h3 className="mt-4 font-display text-lg font-semibold text-[#F8FAFC]">{title}</h3>
      <p className="mt-1.5 max-w-md text-sm text-[#A1A1AA]">{description}</p>
      {actionLabel && actionTo && (
        <Link to={actionTo} className="vidora-btn-primary mt-6 rounded-xl px-5 py-2.5 text-sm font-semibold">
          {actionLabel}
        </Link>
      )}
      {actionLabel && onAction && !actionTo && (
        <button onClick={onAction} className="vidora-btn-primary mt-6 rounded-xl px-5 py-2.5 text-sm font-semibold">
          {actionLabel}
        </button>
      )}
    </div>
  );
};
