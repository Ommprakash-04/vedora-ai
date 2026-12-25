import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import type { Session } from '@supabase/supabase-js';
import { apiRequest } from '../lib/apiClient';
import { isSupabaseConfigured, supabase } from '../lib/supabase';
import type { QuotaSummary, UserProfile } from '../types/api';

interface AuthContextValue {
  session: Session | null;
  profile: UserProfile | null;
  quota: QuotaSummary | null;
  loading: boolean;
  supabaseReady: boolean;
  isAuthenticated: boolean;
  isAdmin: boolean;
  refreshMe: () => Promise<void>;
  signOut: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export const AuthProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [session, setSession] = useState<Session | null>(null);
  const [profile, setProfile] = useState<UserProfile | null>(null);
  const [quota, setQuota] = useState<QuotaSummary | null>(null);
  const [loading, setLoading] = useState<boolean>(true);

  const refreshMe = useCallback(async () => {
    if (!supabase) {
      setProfile(null);
      setQuota(null);
      return;
    }
    const { data } = await supabase.auth.getSession();
    if (!data.session) {
      setSession(null);
      setProfile(null);
      setQuota(null);
      return;
    }
    setSession(data.session);
    try {
      const res = await apiRequest<{ profile: UserProfile; quota: QuotaSummary }>('/auth/me');
      setProfile(res.data.profile);
      setQuota(res.data.quota);
    } catch {
      setProfile(null);
      setQuota(null);
    }
  }, []);

  useEffect(() => {
    let mounted = true;
    const init = async () => {
      if (!supabase) {
        if (mounted) setLoading(false);
        return;
      }
      await refreshMe();
      if (mounted) setLoading(false);
    };
    init();

    if (!supabase) return;

    const { data: listener } = supabase.auth.onAuthStateChange((_event, nextSession) => {
      setSession(nextSession);
      if (nextSession) {
        refreshMe();
      } else {
        setProfile(null);
        setQuota(null);
      }
    });

    return () => {
      mounted = false;
      listener.subscription.unsubscribe();
    };
  }, [refreshMe]);

  const signOut = useCallback(async () => {
    if (supabase) {
      await supabase.auth.signOut();
    }
    setSession(null);
    setProfile(null);
    setQuota(null);
  }, []);

  return (
    <AuthContext.Provider
      value={{
        session,
        profile,
        quota,
        loading,
        supabaseReady: isSupabaseConfigured,
        isAuthenticated: Boolean(session && profile),
        isAdmin: profile?.role === 'ADMIN',
        refreshMe,
        signOut,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
};

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used within AuthProvider');
  return ctx;
}
