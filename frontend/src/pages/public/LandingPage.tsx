import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { motion } from 'framer-motion';
import {
  ArrowRight,
  ChevronDown,
  Cpu,
  Film,
  ImagePlus,
  Layers,
  Lock,
  Play,
  ShieldCheck,
  Sparkles,
  Wand2,
  Zap,
} from 'lucide-react';
import { Navbar } from '../../components/Navbar';
import { Footer } from '../../components/Footer';
import { apiRequest } from '../../lib/apiClient';

const faqs = [
  {
    q: 'How do Text-to-Video and Image-to-Video work on VIDORA AI?',
    a: 'Describe your scene or upload a JPG/PNG/WebP reference frame. Our Java orchestration queue dispatches your job to a configured AI video provider, streams live progress via Server-Sent Events, and runs isolated FFmpeg rendering for crisp MP4 output.',
  },
  {
    q: 'Is VIDORA AI free to use?',
    a: 'Yes! Every registered account includes a transparent daily free-tier allocation for both Text-to-Video and Image-to-Video generations, plus private project storage. Limits are enforced fairly and configurable by administrators.',
  },
  {
    q: 'Are my uploaded images and generated videos private?',
    a: 'Yes. All media is stored inside private Supabase Storage buckets with Row Level Security and served only through authenticated requests or short-lived signed URLs.',
  },
  {
    q: 'What happens if no external AI provider key is configured yet?',
    a: 'VIDORA AI never fakes AI output. In production, it displays a clear provider configuration notice. In local development mode, developers can explicitly enable Development Demo Mode to test the full FFmpeg queue and player pipeline.',
  },
];

export const LandingPage: React.FC = () => {
  const [openFaq, setOpenFaq] = useState<number | null>(0);
  const [planDefaults, setPlanDefaults] = useState({
    dailyT2vLimit: 5,
    dailyI2vLimit: 5,
    maxConcurrentJobs: 2,
    maxStorageBytes: 524288000,
  });

  useEffect(() => {
    apiRequest<typeof planDefaults>('/public/plan-defaults', { auth: false })
      .then((res) => setPlanDefaults(res.data))
      .catch(() => {});
  }, []);

  return (
    <div className="min-h-screen bg-[#09090F] text-[#F8FAFC]">
      <Navbar />

      {/* Hero Section */}
      <section className="relative overflow-hidden bg-vidora-radial vidora-grid-bg">
        <div className="pointer-events-none absolute -top-24 left-1/2 h-96 w-[44rem] -translate-x-1/2 rounded-full bg-[#9333EA]/20 blur-[120px]" />

        <div className="mx-auto max-w-7xl px-4 pb-20 pt-16 sm:px-6 sm:pt-24 lg:px-8">
          <motion.div
            initial={{ opacity: 0, y: 18 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.5 }}
            className="mx-auto max-w-3xl text-center"
          >
            <div className="inline-flex items-center gap-2 rounded-full border border-[#C084FC]/30 bg-[#171323] px-4 py-1.5 text-xs font-medium text-[#C084FC]">
              <Sparkles className="h-3.5 w-3.5" />
              Create. Imagine. Animate.
            </div>

            <h1 className="mt-6 font-display text-4xl font-bold tracking-tight text-[#F8FAFC] sm:text-6xl">
              Direct Cinematic AI Videos{' '}
              <span className="bg-gradient-to-r from-[#9333EA] via-[#C084FC] to-[#E9D5FF] bg-clip-text text-transparent">
                From Prompt or Frame
              </span>
            </h1>

            <p className="mt-6 text-base leading-relaxed text-[#A1A1AA] sm:text-lg">
              VIDORA AI combines pluggable AI video synthesis, durable async orchestration, and isolated FFmpeg
              mastering in a sleek creator studio.
            </p>

            <div className="mt-9 flex flex-col items-center justify-center gap-4 sm:flex-row">
              <Link
                to="/studio/text-to-video"
                className="vidora-btn-primary inline-flex w-full items-center justify-center gap-2 rounded-xl px-6 py-3.5 text-sm font-semibold sm:w-auto"
              >
                <Wand2 className="h-4 w-4" />
                Text-to-Video Studio
                <ArrowRight className="h-4 w-4" />
              </Link>
              <Link
                to="/studio/image-to-video"
                className="inline-flex w-full items-center justify-center gap-2 rounded-xl border border-[#C084FC]/30 bg-[#171323] px-6 py-3.5 text-sm font-semibold text-[#F8FAFC] transition hover:border-[#C084FC] hover:bg-[#1E192E] sm:w-auto"
              >
                <ImagePlus className="h-4 w-4 text-[#C084FC]" />
                Animate an Image
              </Link>
            </div>
          </motion.div>

          {/* Animated Product Preview */}
          <motion.div
            initial={{ opacity: 0, y: 28 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.65, delay: 0.12 }}
            className="mx-auto mt-14 max-w-5xl"
          >
            <div className="vidora-card relative overflow-hidden rounded-3xl p-4 shadow-neon-lg sm:p-6">
              <div className="flex items-center justify-between border-b border-white/10 pb-4">
                <div className="flex items-center gap-2">
                  <span className="h-3 w-3 rounded-full bg-rose-500/80" />
                  <span className="h-3 w-3 rounded-full bg-amber-400/80" />
                  <span className="h-3 w-3 rounded-full bg-emerald-400/80" />
                  <span className="ml-3 font-mono text-xs text-[#A1A1AA]">vidora-studio // render-pipeline</span>
                </div>
                <span className="rounded-full border border-[#C084FC]/30 bg-[#9333EA]/20 px-3 py-1 text-[11px] font-semibold text-[#C084FC]">
                  SSE Live Stream
                </span>
              </div>

              <div className="mt-5 grid gap-6 lg:grid-cols-5">
                <div className="space-y-4 lg:col-span-2">
                  <div className="rounded-2xl border border-white/10 bg-[#09090F] p-4">
                    <p className="text-[11px] font-semibold uppercase tracking-wider text-[#A1A1AA]">Scene Prompt</p>
                    <p className="mt-2 text-sm text-[#F8FAFC]">
                      &ldquo;Neon-lit cybernetic observatory floating above violet storm clouds, slow 35mm crane
                      reveal, volumetric light beams.&rdquo;
                    </p>
                  </div>
                  <div className="grid grid-cols-2 gap-3 text-xs">
                    <div className="rounded-xl border border-white/10 bg-[#09090F] p-3">
                      <span className="text-[#A1A1AA]">Aspect</span>
                      <p className="mt-1 font-semibold text-[#F8FAFC]">16:9 Widescreen</p>
                    </div>
                    <div className="rounded-xl border border-white/10 bg-[#09090F] p-3">
                      <span className="text-[#A1A1AA]">Mastering</span>
                      <p className="mt-1 font-semibold text-[#C084FC]">FFmpeg H.264 MP4</p>
                    </div>
                  </div>
                </div>

                <div className="relative flex flex-col justify-between overflow-hidden rounded-2xl border border-[#C084FC]/25 bg-gradient-to-br from-[#171323] via-[#120D1F] to-[#09090F] p-6 lg:col-span-3">
                  <div className="flex items-center justify-between">
                    <span className="inline-flex items-center gap-2 text-xs font-medium text-[#C084FC]">
                      <Film className="h-4 w-4" /> Preview Monitor
                    </span>
                    <span className="font-mono text-xs text-emerald-400">RENDERING • 88%</span>
                  </div>

                  <div className="my-8 flex items-center justify-center">
                    <motion.div
                      animate={{ scale: [1, 1.08, 1], opacity: [0.85, 1, 0.85] }}
                      transition={{ duration: 3, repeat: Infinity }}
                      className="flex h-20 w-20 items-center justify-center rounded-full border border-[#C084FC]/50 bg-[#9333EA]/30 shadow-neon-md"
                    >
                      <Play className="ml-1 h-8 w-8 text-[#F8FAFC]" />
                    </motion.div>
                  </div>

                  <div className="space-y-2">
                    <div className="h-2 overflow-hidden rounded-full bg-white/10">
                      <motion.div
                        initial={{ width: '25%' }}
                        animate={{ width: ['35%', '92%', '35%'] }}
                        transition={{ duration: 6, repeat: Infinity, ease: 'easeInOut' }}
                        className="h-full rounded-full bg-gradient-to-r from-[#9333EA] to-[#C084FC]"
                      />
                    </div>
                    <div className="flex justify-between font-mono text-[11px] text-[#A1A1AA]">
                      <span>Stage: Transcoding &amp; Thumbnail Extraction</span>
                      <span>720p • 24fps</span>
                    </div>
                  </div>
                </div>
              </div>
            </div>
          </motion.div>
        </div>
      </section>

      {/* Feature Highlights */}
      <section className="mx-auto max-w-7xl px-4 py-20 sm:px-6 lg:px-8">
        <div className="text-center">
          <h2 className="font-display text-3xl font-bold text-[#F8FAFC] sm:text-4xl">
            Engineered for Creators &amp; Production Reliability
          </h2>
          <p className="mx-auto mt-3 max-w-2xl text-sm text-[#A1A1AA]">
            Every generation runs through an auditable queue, private storage, and isolated media workers.
          </p>
        </div>

        <div className="mt-12 grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
          {[
            {
              icon: Wand2,
              title: 'Text-to-Video Studio',
              desc: 'Choose cinematic, realistic, anime, or cartoon styles with provider-verified aspect ratios and durations.',
            },
            {
              icon: ImagePlus,
              title: 'Image-to-Video Motion',
              desc: 'Upload JPG, PNG, or WebP frames with magic-byte validation and animate them with subtle to dynamic motion.',
            },
            {
              icon: Cpu,
              title: 'Pluggable AI Adapters',
              desc: 'Switch cleanly between Replicate, Runway, fal.ai, or self-hosted open-source video diffusion models.',
            },
            {
              icon: Layers,
              title: 'Isolated FFmpeg Worker',
              desc: 'Dedicated Java FFmpeg container validates streams, transcodes H.264 MP4s, and extracts thumbnails safely.',
            },
            {
              icon: Zap,
              title: 'Real-Time SSE Progress',
              desc: 'Track QUEUED, PROCESSING, RENDERING, and COMPLETED transitions live with automatic retry & cancel controls.',
            },
            {
              icon: Lock,
              title: 'Private Supabase Vault',
              desc: 'Row Level Security, verified JWT claims, and signed URLs keep every prompt, image, and MP4 strictly yours.',
            },
          ].map((f) => {
            const Icon = f.icon;
            return (
              <div key={f.title} className="vidora-card vidora-card-hover rounded-2xl p-6">
                <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-[#9333EA]/20 text-[#C084FC]">
                  <Icon className="h-5 w-5" />
                </div>
                <h3 className="mt-4 font-display text-lg font-semibold text-[#F8FAFC]">{f.title}</h3>
                <p className="mt-2 text-sm leading-relaxed text-[#A1A1AA]">{f.desc}</p>
              </div>
            );
          })}
        </div>
      </section>

      {/* How It Works */}
      <section className="border-y border-white/10 bg-[#0D0B14] py-20">
        <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
          <h2 className="text-center font-display text-3xl font-bold text-[#F8FAFC]">How VIDORA AI Works</h2>
          <div className="mt-12 grid gap-8 md:grid-cols-3">
            {[
              {
                step: '01',
                title: 'Compose or Upload',
                desc: 'Write a detailed scene prompt or upload a high-res reference image to your private bucket.',
              },
              {
                step: '02',
                title: 'Async AI Synthesis',
                desc: 'Our Spring Boot engine enforces quotas, queues an idempotent job, and streams live status.',
              },
              {
                step: '03',
                title: 'FFmpeg Mastering & Export',
                desc: 'The isolated FFmpeg worker normalizes MP4 output, extracts a thumbnail, and delivers a secure download.',
              },
            ].map((item) => (
              <div key={item.step} className="vidora-card rounded-2xl p-6">
                <span className="font-mono text-2xl font-bold text-[#C084FC]">{item.step}</span>
                <h3 className="mt-3 font-display text-xl font-semibold text-[#F8FAFC]">{item.title}</h3>
                <p className="mt-2 text-sm text-[#A1A1AA]">{item.desc}</p>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* Free Plan Section */}
      <section className="mx-auto max-w-5xl px-4 py-20 sm:px-6 lg:px-8">
        <div className="vidora-card relative overflow-hidden rounded-3xl p-8 sm:p-10">
          <div className="grid gap-8 md:grid-cols-2 md:items-center">
            <div>
              <span className="inline-flex items-center gap-1.5 rounded-full bg-[#9333EA]/20 px-3 py-1 text-xs font-semibold text-[#C084FC]">
                <ShieldCheck className="h-3.5 w-3.5" /> Transparent Free Tier
              </span>
              <h2 className="mt-4 font-display text-3xl font-bold text-[#F8FAFC]">
                Start Creating With Clear Daily Quotas
              </h2>
              <p className="mt-3 text-sm leading-relaxed text-[#A1A1AA]">
                No surprise paywalls or misleading &ldquo;unlimited&rdquo; claims. Every account receives predictable
                daily generation allowances managed fairly on the server.
              </p>
              <Link
                to="/register"
                className="vidora-btn-primary mt-6 inline-flex items-center gap-2 rounded-xl px-5 py-3 text-sm font-semibold"
              >
                Create Free Account
                <ArrowRight className="h-4 w-4" />
              </Link>
            </div>

            <div className="grid grid-cols-2 gap-4">
              <div className="rounded-2xl border border-white/10 bg-[#09090F] p-4">
                <p className="text-xs text-[#A1A1AA]">Text-to-Video</p>
                <p className="mt-1 font-display text-2xl font-bold text-[#F8FAFC]">
                  {planDefaults.dailyT2vLimit} <span className="text-xs font-normal text-[#A1A1AA]">/ day</span>
                </p>
              </div>
              <div className="rounded-2xl border border-white/10 bg-[#09090F] p-4">
                <p className="text-xs text-[#A1A1AA]">Image-to-Video</p>
                <p className="mt-1 font-display text-2xl font-bold text-[#F8FAFC]">
                  {planDefaults.dailyI2vLimit} <span className="text-xs font-normal text-[#A1A1AA]">/ day</span>
                </p>
              </div>
              <div className="rounded-2xl border border-white/10 bg-[#09090F] p-4">
                <p className="text-xs text-[#A1A1AA]">Concurrent Jobs</p>
                <p className="mt-1 font-display text-2xl font-bold text-[#C084FC]">
                  {planDefaults.maxConcurrentJobs} <span className="text-xs font-normal text-[#A1A1AA]">active</span>
                </p>
              </div>
              <div className="rounded-2xl border border-white/10 bg-[#09090F] p-4">
                <p className="text-xs text-[#A1A1AA]">Private Storage</p>
                <p className="mt-1 font-display text-2xl font-bold text-[#F8FAFC]">
                  {Math.round(planDefaults.maxStorageBytes / (1024 * 1024))} MB
                </p>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* FAQ */}
      <section className="mx-auto max-w-4xl px-4 pb-24 sm:px-6 lg:px-8">
        <h2 className="text-center font-display text-3xl font-bold text-[#F8FAFC]">Frequently Asked Questions</h2>
        <div className="mt-8 space-y-3">
          {faqs.map((faq, idx) => {
            const isOpen = openFaq === idx;
            return (
              <div key={faq.q} className="vidora-card rounded-2xl">
                <button
                  onClick={() => setOpenFaq(isOpen ? null : idx)}
                  className="flex w-full items-center justify-between px-6 py-4 text-left"
                >
                  <span className="text-sm font-semibold text-[#F8FAFC] sm:text-base">{faq.q}</span>
                  <ChevronDown
                    className={`h-5 w-5 shrink-0 text-[#C084FC] transition-transform ${isOpen ? 'rotate-180' : ''}`}
                  />
                </button>
                {isOpen && <p className="px-6 pb-5 text-sm leading-relaxed text-[#A1A1AA]">{faq.a}</p>}
              </div>
            );
          })}
        </div>
      </section>

      <Footer />
    </div>
  );
};
