import React from 'react';
import { Link } from 'react-router-dom';

export const BrandLogo: React.FC<{ to?: string; compact?: boolean }> = ({ to = '/', compact = false }) => {
  return (
    <Link to={to} className="inline-flex items-center gap-2.5 group focus:outline-none">
      <div className="relative flex h-9 w-9 items-center justify-center rounded-xl bg-gradient-to-br from-[#9333EA] to-[#C084FC] shadow-neon-sm transition-transform duration-200 group-hover:scale-105">
        <svg viewBox="0 0 24 24" className="h-5 w-5 text-[#F8FAFC]" fill="none" stroke="currentColor" strokeWidth="2.2">
          <polygon points="6 4 20 12 6 20 6 4" fill="currentColor" fillOpacity="0.25" />
          <path d="M6 4l14 8-14 8V4z" strokeLinejoin="round" />
        </svg>
        <span className="absolute -inset-0.5 rounded-xl bg-[#C084FC]/20 blur-sm -z-10" />
      </div>
      {!compact && (
        <div className="flex flex-col leading-none">
          <span className="font-display text-lg font-bold tracking-tight text-[#F8FAFC]">
            VIDORA <span className="text-[#C084FC]">AI</span>
          </span>
          <span className="text-[10px] font-medium tracking-widest text-[#A1A1AA] uppercase">
            Create. Imagine. Animate.
          </span>
        </div>
      )}
    </Link>
  );
};
