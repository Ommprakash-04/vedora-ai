import React from 'react';
import { AlertTriangle, X } from 'lucide-react';

interface ConfirmModalProps {
  open: boolean;
  title: string;
  message: string;
  confirmLabel?: string;
  destructive?: boolean;
  loading?: boolean;
  onConfirm: () => void;
  onCancel: () => void;
}

export const ConfirmModal: React.FC<ConfirmModalProps> = ({
  open,
  title,
  message,
  confirmLabel = 'Confirm',
  destructive = false,
  loading = false,
  onConfirm,
  onCancel,
}) => {
  if (!open) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4 backdrop-blur-sm">
      <div className="vidora-card relative w-full max-w-md rounded-2xl p-6">
        <button
          onClick={onCancel}
          aria-label="Close modal"
          className="absolute right-4 top-4 rounded-lg p-1 text-[#A1A1AA] hover:bg-white/5 hover:text-[#F8FAFC]"
        >
          <X className="h-4 w-4" />
        </button>
        <div className="flex items-start gap-3">
          <div className={`rounded-xl p-2.5 ${destructive ? 'bg-rose-500/15 text-rose-400' : 'bg-[#9333EA]/20 text-[#C084FC]'}`}>
            <AlertTriangle className="h-5 w-5" />
          </div>
          <div>
            <h3 className="font-display text-lg font-semibold text-[#F8FAFC]">{title}</h3>
            <p className="mt-1.5 text-sm text-[#A1A1AA]">{message}</p>
          </div>
        </div>
        <div className="mt-6 flex justify-end gap-3">
          <button
            onClick={onCancel}
            disabled={loading}
            className="rounded-xl border border-white/10 px-4 py-2 text-sm font-medium text-[#F8FAFC] hover:bg-white/5"
          >
            Cancel
          </button>
          <button
            onClick={onConfirm}
            disabled={loading}
            className={`rounded-xl px-4 py-2 text-sm font-semibold text-white transition ${
              destructive ? 'bg-rose-600 hover:bg-rose-500' : 'vidora-btn-primary'
            } disabled:opacity-50`}
          >
            {loading ? 'Processing...' : confirmLabel}
          </button>
        </div>
      </div>
    </div>
  );
};
