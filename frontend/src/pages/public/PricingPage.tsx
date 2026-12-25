import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Check, ShieldCheck } from 'lucide-react';
import { Navbar } from '../../components/Navbar';
import { Footer } from '../../components/Footer';
import { apiRequest } from '../../lib/apiClient';

export const PricingPage: React.FC = () => {
  const [defaults, setDefaults] = useState({
    dailyT2vLimit: 5,
    dailyI2vLimit: 5,
    maxConcurrentJobs: 2,
    maxStorageBytes: 524288000,
    assetRetentionDays: 14,
  });

  useEffect(() => {
    apiRequest<typeof defaults>('/public/plan-defaults', { auth: false })
      .then((res) => setDefaults(res.data))
      .catch(() => {});
  }, []);

  return (
    <div className="min-h-screen bg-[#09090F] text-[#F8FAFC]">
      <Navbar />
      <main className="mx-auto max-w-5xl px-4 py-16 sm:px-6 lg:px-8">
        <div className="text-center">
          <h1 className="font-display text-4xl font-bold sm:text-5xl">Free Usage &amp; Fair Quotas</h1>
          <p className="mx-auto mt-4 max-w-2xl text-sm text-[#A1A1AA]">
            VIDORA AI operates with transparent, administrator-configurable free quotas. No subscriptions or payment
            cards are required.
          </p>
        </div>

        <div className="mt-12 grid gap-8 md:grid-cols-2">
          <div className="vidora-card rounded-3xl border-[#C084FC]/35 p-8 shadow-neon-md">
            <div className="flex items-center justify-between">
              <h2 className="font-display text-2xl font-bold">Creator Free Tier</h2>
              <span className="rounded-full bg-[#9333EA]/25 px-3 py-1 text-xs font-semibold text-[#C084FC]">
                Active Default
              </span>
            </div>
            <p className="mt-3 text-sm text-[#A1A1AA]">
              Full access to Text-to-Video, Image-to-Video, Project Management, and MP4 downloads within daily quotas.
            </p>
            <div className="mt-6 font-display text-4xl font-bold text-[#F8FAFC]">
              \$0 <span className="text-sm font-normal text-[#A1A1AA]">/ forever free tier</span>
            </div>

            <ul className="mt-6 space-y-3 text-sm text-[#F8FAFC]">
              {[
                `${defaults.dailyT2vLimit} Text-to-Video generations per day`,
                `${defaults.dailyI2vLimit} Image-to-Video generations per day`,
                `Up to ${defaults.maxConcurrentJobs} concurrent background jobs`,
                `${Math.round(defaults.maxStorageBytes / (1024 * 1024))} MB private Supabase Storage`,
                `${defaults.assetRetentionDays}-day retention on temporary source uploads`,
                'FFmpeg H.264 MP4 normalization & thumbnail extraction',
              ].map((item) => (
                <li key={item} className="flex items-center gap-2.5">
                  <Check className="h-4 w-4 shrink-0 text-[#C084FC]" />
                  <span>{item}</span>
                </li>
              ))}
            </ul>

            <Link
              to="/register"
              className="vidora-btn-primary mt-8 block rounded-xl px-5 py-3 text-center text-sm font-semibold"
            >
              Get Started Free
            </Link>
          </div>

          <div className="vidora-card flex flex-col justify-between rounded-3xl p-8">
            <div>
              <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-[#9333EA]/20 text-[#C084FC]">
                <ShieldCheck className="h-5 w-5" />
              </div>
              <h2 className="mt-4 font-display text-2xl font-bold">Custom &amp; Team Quotas</h2>
              <p className="mt-3 text-sm leading-relaxed text-[#A1A1AA]">
                Platform administrators can customize per-user daily limits, concurrent job slots, and storage
                capacities directly inside the secure Admin Console—making VIDORA AI ideal for studios, classrooms, and
                internal creative teams.
              </p>
            </div>

            <Link
              to="/contact"
              className="mt-8 block rounded-xl border border-white/15 bg-[#09090F] px-5 py-3 text-center text-sm font-semibold text-[#F8FAFC] hover:border-[#C084FC]/40"
            >
              Contact Administrator Team
            </Link>
          </div>
        </div>
      </main>
      <Footer />
    </div>
  );
};
