import React from 'react';
import { Cpu, Layers, ShieldCheck, Sparkles } from 'lucide-react';
import { Navbar } from '../../components/Navbar';
import { Footer } from '../../components/Footer';

export const AboutPage: React.FC = () => (
  <div className="min-h-screen bg-[#09090F] text-[#F8FAFC]">
    <Navbar />
    <main className="mx-auto max-w-5xl px-4 py-16 sm:px-6 lg:px-8">
      <div className="max-w-3xl">
        <span className="inline-flex items-center gap-2 rounded-full bg-[#9333EA]/20 px-3 py-1 text-xs font-semibold text-[#C084FC]">
          <Sparkles className="h-3.5 w-3.5" /> About VIDORA AI
        </span>
        <h1 className="mt-4 font-display text-4xl font-bold sm:text-5xl">
          Built on Real Engineering, Not Smoke and Mirrors
        </h1>
        <p className="mt-5 text-base leading-relaxed text-[#A1A1AA]">
          VIDORA AI was architected to bridge generative video models with production-grade media pipelines. Instead of
          locking creators into one proprietary model or fragile browser scripts, our Java 21 orchestration layer
          coordinates pluggable AI adapters, durable PostgreSQL job queues, and isolated FFmpeg worker containers.
        </p>
      </div>

      <div className="mt-12 grid gap-6 md:grid-cols-3">
        {[
          {
            icon: Cpu,
            title: 'Vendor-Agnostic AI',
            desc: 'Support for Replicate, Runway, fal.ai, and self-hosted open-source diffusion gateways behind one clean interface.',
          },
          {
            icon: Layers,
            title: 'Deterministic Media',
            desc: 'Every output is inspected with ffprobe, transcoded safely to H.264 MP4, and thumbnailed in isolated containers.',
          },
          {
            icon: ShieldCheck,
            title: 'Privacy First',
            desc: 'Supabase Auth JWTs, Postgres Row Level Security, and private bucket signed URLs protect every frame.',
          },
        ].map((card) => {
          const Icon = card.icon;
          return (
            <div key={card.title} className="vidora-card rounded-2xl p-6">
              <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-[#9333EA]/20 text-[#C084FC]">
                <Icon className="h-5 w-5" />
              </div>
              <h2 className="mt-4 font-display text-lg font-semibold">{card.title}</h2>
              <p className="mt-2 text-sm text-[#A1A1AA]">{card.desc}</p>
            </div>
          );
        })}
      </div>
    </main>
    <Footer />
  </div>
);
