import React from 'react';
import { Link } from 'react-router-dom';
import { Activity, ArrowRight, Cpu, Film, ImagePlus, Lock, Server, Sparkles } from 'lucide-react';
import { Navbar } from '../../components/Navbar';
import { Footer } from '../../components/Footer';

const featureGroups = [
  {
    icon: Sparkles,
    title: 'Text-to-Video Direction',
    points: [
      'Cinematic, realistic, anime, and cartoon style presets validated against provider capabilities.',
      'Flexible 16:9 widescreen, 9:16 vertical shorts, and 1:1 square aspect ratios.',
      'Idempotent request submission prevents duplicate quota deductions.',
    ],
  },
  {
    icon: ImagePlus,
    title: 'Image-to-Video Animation',
    points: [
      'Strict JPG, PNG, and WebP verification with magic-byte inspection and 10 MB cap.',
      'Motion intensity controls (subtle, moderate, dynamic) for tailored camera movement.',
      'Temporary upload retention cleanup keeps your storage quota clean.',
    ],
  },
  {
    icon: Cpu,
    title: 'Pluggable AI Architecture',
    points: [
      'Vendor-neutral Java provider interface supporting Replicate, Runway ML, fal.ai, and self-hosted gateways.',
      'Real-time capability discovery via /api/providers before any job is queued.',
      'Zero fake AI output: clear setup guidance when external credentials are absent.',
    ],
  },
  {
    icon: Film,
    title: 'Isolated FFmpeg Worker',
    points: [
      'Runs in a separate container with strict timeouts, file-size bounds, and zero shell injection.',
      'Normalizes H.264 MP4 output, inspects streams with ffprobe, and extracts thumbnails.',
      'Supports aspect conversion, audio muxing, and fade-merged video sequences.',
    ],
  },
  {
    icon: Activity,
    title: 'Durable Async Engine & SSE',
    points: [
      'Database-backed job queue with atomic worker claims and exponential backoff retries.',
      'Live Server-Sent Events stream QUEUED, PROCESSING, RENDERING, and COMPLETED updates.',
      'Automatic recovery for orphaned jobs and clean cancellation support.',
    ],
  },
  {
    icon: Lock,
    title: 'Zero-Trust Security',
    points: [
      'Supabase Auth JWT verification in Spring Security with database-enforced RBAC.',
      'Row Level Security on every PostgreSQL table and private Storage bucket.',
      'Signed URLs and authenticated byte streams protect all generated assets.',
    ],
  },
];

export const FeaturesPage: React.FC = () => (
  <div className="min-h-screen bg-[#09090F] text-[#F8FAFC]">
    <Navbar />
    <main className="mx-auto max-w-7xl px-4 py-16 sm:px-6 lg:px-8">
      <div className="mx-auto max-w-3xl text-center">
        <span className="inline-flex items-center gap-2 rounded-full border border-[#C084FC]/30 bg-[#171323] px-4 py-1 text-xs font-medium text-[#C084FC]">
          <Server className="h-3.5 w-3.5" /> Full-Stack Video Platform
        </span>
        <h1 className="mt-5 font-display text-4xl font-bold sm:text-5xl">
          Every Tool You Need to <span className="text-[#C084FC]">Create, Imagine &amp; Animate</span>
        </h1>
        <p className="mt-4 text-base text-[#A1A1AA]">
          Built with React, Java 21 Spring Boot, Supabase PostgreSQL, and isolated FFmpeg workers.
        </p>
      </div>

      <div className="mt-14 grid gap-6 md:grid-cols-2 lg:grid-cols-3">
        {featureGroups.map((g) => {
          const Icon = g.icon;
          return (
            <div key={g.title} className="vidora-card vidora-card-hover rounded-2xl p-6">
              <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-[#9333EA]/20 text-[#C084FC]">
                <Icon className="h-5 w-5" />
              </div>
              <h2 className="mt-4 font-display text-xl font-semibold text-[#F8FAFC]">{g.title}</h2>
              <ul className="mt-4 space-y-2.5 text-sm text-[#A1A1AA]">
                {g.points.map((pt) => (
                  <li key={pt} className="flex items-start gap-2">
                    <span className="mt-1.5 h-1.5 w-1.5 shrink-0 rounded-full bg-[#C084FC]" />
                    <span>{pt}</span>
                  </li>
                ))}
              </ul>
            </div>
          );
        })}
      </div>

      <div className="mt-16 text-center">
        <Link
          to="/register"
          className="vidora-btn-primary inline-flex items-center gap-2 rounded-xl px-6 py-3.5 text-sm font-semibold"
        >
          Launch Your Workspace <ArrowRight className="h-4 w-4" />
        </Link>
      </div>
    </main>
    <Footer />
  </div>
);
