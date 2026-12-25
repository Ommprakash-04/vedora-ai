import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, Sparkles } from 'lucide-react';
import { Navbar } from '../../components/Navbar';
import { Footer } from '../../components/Footer';
import { apiRequest } from '../../lib/apiClient';

interface TemplateItem {
  id: string;
  title: string;
  category: string;
  style: string;
  aspectRatio: string;
  prompt: string;
}

const FALLBACK_TEMPLATES: TemplateItem[] = [
  {
    id: 'cyberpunk-rain',
    title: 'Cyberpunk Neon Rain',
    category: 'Sci-Fi',
    style: 'cinematic',
    aspectRatio: '16:9',
    prompt:
      'A rain-soaked cyberpunk boulevard at midnight, glowing purple neon signs reflecting on wet asphalt, slow cinematic dolly forward, 4k anamorphic lens',
  },
  {
    id: 'product-reveal',
    title: 'Luxury Product Orbit',
    category: 'Commercial',
    style: 'realistic',
    aspectRatio: '1:1',
    prompt:
      'Minimalist obsidian smartwatch rotating in dramatic rim lighting over dark volcanic stone, soft purple volumetric mist, ultra crisp studio macro shot',
  },
  {
    id: 'anime-skyline',
    title: 'Anime Floating Citadel',
    category: 'Anime',
    style: 'anime',
    aspectRatio: '9:16',
    prompt:
      'Hand-painted anime sky island drifting above twilight clouds, glowing violet energy crystals, cherry blossoms carried by wind',
  },
  {
    id: 'cartoon-mascot',
    title: '3D Stylized Robot Explorer',
    category: 'Animation',
    style: 'cartoon',
    aspectRatio: '16:9',
    prompt:
      'Charming small rounded purple-and-silver robot discovering a bioluminescent crystal cave, expressive glowing eyes, soft global illumination',
  },
];

export const TemplatesPage: React.FC = () => {
  const [templates, setTemplates] = useState<TemplateItem[]>(FALLBACK_TEMPLATES);
  const [category, setCategory] = useState<string>('ALL');

  useEffect(() => {
    apiRequest<TemplateItem[]>('/public/templates', { auth: false })
      .then((res) => {
        if (res.data?.length) setTemplates(res.data);
      })
      .catch(() => {});
  }, []);

  const categories = ['ALL', ...Array.from(new Set(templates.map((t) => t.category)))];
  const filtered = category === 'ALL' ? templates : templates.filter((t) => t.category === category);

  return (
    <div className="min-h-screen bg-[#09090F] text-[#F8FAFC]">
      <Navbar />
      <main className="mx-auto max-w-7xl px-4 py-16 sm:px-6 lg:px-8">
        <div className="flex flex-col justify-between gap-6 md:flex-row md:items-end">
          <div>
            <h1 className="font-display text-4xl font-bold">Prompt Templates</h1>
            <p className="mt-2 text-sm text-[#A1A1AA]">
              Start faster with curated scene blueprints. Click any template to load it into Text-to-Video Studio.
            </p>
          </div>

          <div className="flex flex-wrap gap-2">
            {categories.map((cat) => (
              <button
                key={cat}
                onClick={() => setCategory(cat)}
                className={`rounded-xl px-3.5 py-1.5 text-xs font-semibold transition ${
                  category === cat
                    ? 'bg-[#9333EA] text-white shadow-neon-sm'
                    : 'border border-white/10 bg-[#171323] text-[#A1A1AA] hover:text-[#F8FAFC]'
                }`}
              >
                {cat}
              </button>
            ))}
          </div>
        </div>

        <div className="mt-10 grid gap-6 md:grid-cols-2">
          {filtered.map((t) => {
            const studioUrl = `/studio/text-to-video?prompt=${encodeURIComponent(t.prompt)}&style=${encodeURIComponent(
              t.style
            )}&aspectRatio=${encodeURIComponent(t.aspectRatio)}`;
            return (
              <div key={t.id} className="vidora-card vidora-card-hover flex flex-col justify-between rounded-2xl p-6">
                <div>
                  <div className="flex items-center justify-between">
                    <span className="rounded-full bg-[#9333EA]/20 px-3 py-1 text-xs font-semibold text-[#C084FC]">
                      {t.category}
                    </span>
                    <span className="font-mono text-xs text-[#A1A1AA]">
                      {t.style} • {t.aspectRatio}
                    </span>
                  </div>
                  <h2 className="mt-4 font-display text-xl font-semibold text-[#F8FAFC]">{t.title}</h2>
                  <p className="mt-3 rounded-xl border border-white/10 bg-[#09090F] p-3.5 text-sm leading-relaxed text-[#A1A1AA]">
                    {t.prompt}
                  </p>
                </div>

                <Link
                  to={studioUrl}
                  className="vidora-btn-primary mt-5 inline-flex items-center justify-center gap-2 rounded-xl px-4 py-2.5 text-sm font-semibold"
                >
                  <Sparkles className="h-4 w-4" />
                  Use in Studio
                  <ArrowRight className="h-4 w-4" />
                </Link>
              </div>
            );
          })}
        </div>
      </main>
      <Footer />
    </div>
  );
};
