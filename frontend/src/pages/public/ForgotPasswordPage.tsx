import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { AlertCircle, CheckCircle2, KeyRound } from 'lucide-react';
import { Navbar } from '../../components/Navbar';
import { Footer } from '../../components/Footer';
import { useAuth } from '../../context/AuthContext';
import { supabase } from '../../lib/supabase';

export const ForgotPasswordPage: React.FC = () => {
  const { supabaseReady } = useAuth();
  const [email, setEmail] = useState('');
  const [loading, setLoading] = useState(false);
  const [sent, setSent] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleReset = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!supabase) return;
    setLoading(true);
    setError(null);
    const { error: err } = await supabase.auth.resetPasswordForEmail(email.trim(), {
      redirectTo: `${window.location.origin}/reset-password`,
    });
    setLoading(false);
    if (err) {
      setError(err.message);
      return;
    }
    setSent(true);
  };

  return (
    <div className="min-h-screen bg-[#09090F] text-[#F8FAFC]">
      <Navbar />
      <main className="mx-auto flex max-w-md flex-col justify-center px-4 py-16 sm:px-6">
        <div className="vidora-card rounded-3xl p-7 sm:p-8">
          {sent ? (
            <div className="py-4 text-center">
              <CheckCircle2 className="mx-auto h-12 w-12 text-emerald-400" />
              <h1 className="mt-4 font-display text-2xl font-bold">Reset Link Sent</h1>
              <p className="mt-2 text-sm text-[#A1A1AA]">
                If an account exists for <span className="font-semibold text-[#F8FAFC]">{email}</span>, you&apos;ll
                receive a password recovery link shortly.
              </p>
              <Link to="/login" className="mt-6 inline-block text-sm font-semibold text-[#C084FC] hover:underline">
                Return to Sign In
              </Link>
            </div>
          ) : (
            <>
              <h1 className="font-display text-2xl font-bold">Reset Your Password</h1>
              <p className="mt-1.5 text-sm text-[#A1A1AA]">
                Enter your account email and we&apos;ll send a secure recovery link.
              </p>

              {error && (
                <div className="mt-4 flex items-start gap-2 rounded-xl border border-rose-500/30 bg-rose-500/10 p-3 text-xs text-rose-300">
                  <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
                  <span>{error}</span>
                </div>
              )}

              <form onSubmit={handleReset} className="mt-6 space-y-4">
                <div>
                  <label className="mb-1.5 block text-xs font-medium text-[#A1A1AA]">Account Email</label>
                  <input
                    type="email"
                    required
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    placeholder="you@example.com"
                    className="w-full rounded-xl border border-white/10 bg-[#09090F] px-3.5 py-2.5 text-sm text-[#F8FAFC] focus:border-[#C084FC] focus:outline-none"
                  />
                </div>
                <button
                  type="submit"
                  disabled={loading || !supabaseReady}
                  className="vidora-btn-primary inline-flex w-full items-center justify-center gap-2 rounded-xl px-5 py-3 text-sm font-semibold"
                >
                  <KeyRound className="h-4 w-4" />
                  {loading ? 'Sending...' : 'Send Recovery Link'}
                </button>
              </form>
            </>
          )}
        </div>
      </main>
      <Footer />
    </div>
  );
};
