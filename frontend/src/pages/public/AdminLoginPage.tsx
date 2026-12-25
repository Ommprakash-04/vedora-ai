import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { AlertCircle, ShieldCheck } from 'lucide-react';
import { Navbar } from '../../components/Navbar';
import { Footer } from '../../components/Footer';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import { apiRequest } from '../../lib/apiClient';
import { supabase } from '../../lib/supabase';
import type { UserProfile } from '../../types/api';

export const AdminLoginPage: React.FC = () => {
  const { supabaseReady, refreshMe, signOut } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleAdminLogin = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!supabase) {
      setError('Supabase Auth is not configured.');
      return;
    }
    setLoading(true);
    setError(null);

    const { error: authErr } = await supabase.auth.signInWithPassword({
      email: email.trim(),
      password,
    });
    if (authErr) {
      setError(authErr.message);
      setLoading(false);
      return;
    }

    try {
      const me = await apiRequest<{ profile: UserProfile }>('/auth/me');
      if (me.data.profile.role !== 'ADMIN') {
        await signOut();
        setError('Access denied: this account has USER role, not ADMIN. Promote it in Supabase SQL Editor first.');
        setLoading(false);
        return;
      }
      await refreshMe();
      showToast('success', 'Admin Console unlocked');
      navigate('/admin', { replace: true });
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to verify admin privileges.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen bg-[#09090F] text-[#F8FAFC]">
      <Navbar />
      <main className="mx-auto flex max-w-md flex-col justify-center px-4 py-16 sm:px-6">
        <div className="vidora-card rounded-3xl border-amber-500/30 p-7 sm:p-8">
          <div className="flex items-center gap-3">
            <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-amber-500/20 text-amber-300">
              <ShieldCheck className="h-6 w-6" />
            </div>
            <div>
              <h1 className="font-display text-2xl font-bold">Admin Portal Login</h1>
              <p className="text-xs text-[#A1A1AA]">Sign in with your administrator Gmail account</p>
            </div>
          </div>

          {error && (
            <div className="mt-5 flex items-start gap-2.5 rounded-xl border border-rose-500/30 bg-rose-500/10 p-3.5 text-xs text-rose-300">
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{error}</span>
            </div>
          )}

          <form onSubmit={handleAdminLogin} className="mt-6 space-y-4">
            <div>
              <label className="mb-1.5 block text-xs font-medium text-[#A1A1AA]">Admin Email (Gmail)</label>
              <input
                type="email"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="admin@gmail.com"
                className="w-full rounded-xl border border-white/10 bg-[#09090F] px-3.5 py-2.5 text-sm text-[#F8FAFC] focus:border-amber-400 focus:outline-none"
              />
            </div>

            <div>
              <label className="mb-1.5 block text-xs font-medium text-[#A1A1AA]">Password</label>
              <input
                type="password"
                required
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="••••••••"
                className="w-full rounded-xl border border-white/10 bg-[#09090F] px-3.5 py-2.5 text-sm text-[#F8FAFC] focus:border-amber-400 focus:outline-none"
              />
            </div>

            <button
              type="submit"
              disabled={loading || !supabaseReady}
              className="vidora-btn-primary inline-flex w-full items-center justify-center gap-2 rounded-xl px-5 py-3 text-sm font-semibold"
            >
              <ShieldCheck className="h-4 w-4" />
              {loading ? 'Verifying Admin Role...' : 'Sign In to Admin Panel'}
            </button>
          </form>

          <p className="mt-5 text-center text-xs text-[#A1A1AA]">
            Standard creator?{' '}
            <Link to="/login" className="font-semibold text-[#C084FC] hover:underline">
              Creator Sign In
            </Link>
          </p>
        </div>
      </main>
      <Footer />
    </div>
  );
};
