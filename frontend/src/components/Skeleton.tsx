import React from 'react';

export const Skeleton: React.FC<{ className?: string }> = ({ className = 'h-6 w-full' }) => (
  <div className={`animate-pulse rounded-xl bg-white/5 ${className}`} />
);

export const CardSkeleton: React.FC = () => (
  <div className="vidora-card rounded-2xl p-5 space-y-3">
    <Skeleton className="h-36 w-full rounded-xl" />
    <Skeleton className="h-4 w-2/3" />
    <Skeleton className="h-3 w-1/2" />
  </div>
);
