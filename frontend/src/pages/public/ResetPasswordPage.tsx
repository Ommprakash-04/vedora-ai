import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { AlertCircle, KeyRound } from 'lucide-react';
import { Navbar } from '../../components/Navbar';
import { Footer } from '../../components/Footer';
import { supabase } from '../../lib/supabase';
import { useToast } from '../../context/ToastContext';

export const ResetPasswordPage: React.FC = () => {
  const navigate = useNavigate();
  const { showToast } = useToast();
  const [password, setPassword] = useState('');
  const [confirm, setConfirm] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleUpdate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (password.length < 8) {
      setError('Password must be at least 8 characters.');
      return;
    }
    if (password !== confirm) {
      setError('Passwords do not match.');
      return;
    }
    if (!supabase) return;
    setLoading(true);
    setError(null);
    const { error: err } = await supabase.auth.updateUser({ password });
    setLoading(false);
    if (err) {
      setError(err.message);
      return;
    }
    showToast('success', 'Password updated', 'You can now continue in your studio.');
    navigate('/dashboard', { replace: true });
  };

  return (
    <div className="min-h-screen bg-[#09090F] text-[#F8FAFC]">
      <Navbar />
      <main className="mx-auto flex max-w-md flex-col justify-center px-4 py-16 sm:px-6">
        <div className="vidora-card rounded-3xl p-7 sm:p-8">
          <h1 className="font-display text-2xl font-bold">Choose a New Password</h1>
          <p className="mt-1.5 text-sm text-[#A1A1AA]">Enter a strong new password for your VIDORA AI account.</p>

          {error && (
            <div className="mt-4 flex items-start gap-2 rounded-xl border border-rose-500/30 bg-rose-500/10 p-3 text-xs text-rose-300">
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{error}</span>
            </div>
          )}

          <form onSubmit={handleUpdate} className="mt-6 space-y-4">
            <div>
              <label className="mb-1.5 block text-xs font-medium text-[#A1A1AA]">New Password</label>
              <input
                type="password"
                required
                minLength={8}
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                className="w-full rounded-xl border border-white/10 bg-[#09090F] px-3.5 py-2.5 text-sm text-[#F8FAFC] focus:border-[#C084FC] focus:outline-none"
              />
            </div>
            <div>
              <label className="mb-1.5 block text-xs font-medium text-[#A1A1AA]">Confirm Password</label>
              <input
                type="password"
                required
                minLength={8}
                value={confirm}
                onChange={(e) => setConfirm(e.target.value)}
                className="w-full rounded-xl border border-white/10 bg-[#09090F] px-3.5 py-2.5 text-sm text-[#F8FAFC] focus:border-[#C084FC] focus:outline-none"
              />
            </div>
            <button
              type="submit"
              disabled={loading}
              className="vidora-btn-primary inline-flex w-full items-center justify-center gap-2 rounded-xl px-5 py-3 text-sm font-semibold"
            >
              <KeyRound className="h-4 w-4" />
              {loading ? 'Updating...' : 'Update Password'}
            </button>
          </form>
        </div>
      </main>
      <Footer />
    </div>
  );
};
