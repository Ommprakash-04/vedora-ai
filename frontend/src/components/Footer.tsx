import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { X } from 'lucide-react';
import { BrandLogo } from './BrandLogo';

type LegalDoc = 'privacy' | 'terms' | null;

export const Footer: React.FC = () => {
  const [legalModal, setLegalModal] = useState<LegalDoc>(null);

  return (
    <footer className="border-t border-white/10 bg-[#09090F]">
      <div className="mx-auto max-w-7xl px-4 py-12 sm:px-6 lg:px-8">
        <div className="grid gap-10 md:grid-cols-4">
          <div className="space-y-4 md:col-span-2">
            <BrandLogo />
            <p className="max-w-md text-sm leading-relaxed text-[#A1A1AA]">
              VIDORA AI empowers creators, filmmakers, and storytellers to turn prompts and still imagery into
              high-definition videos with transparent quotas and isolated FFmpeg rendering.
            </p>
          </div>

          <div>
            <h3 className="text-xs font-semibold uppercase tracking-wider text-[#F8FAFC]">Platform</h3>
            <ul className="mt-4 space-y-2.5 text-sm text-[#A1A1AA]">
              <li><Link to="/features" className="hover:text-[#C084FC]">Features</Link></li>
              <li><Link to="/templates" className="hover:text-[#C084FC]">Prompt Templates</Link></li>
              <li><Link to="/pricing" className="hover:text-[#C084FC]">Free Plan &amp; Quotas</Link></li>
              <li><Link to="/about" className="hover:text-[#C084FC]">About VIDORA AI</Link></li>
              <li><Link to="/contact" className="hover:text-[#C084FC]">Contact Support</Link></li>
            </ul>
          </div>

          <div>
            <h3 className="text-xs font-semibold uppercase tracking-wider text-[#F8FAFC]">Legal &amp; Trust</h3>
            <ul className="mt-4 space-y-2.5 text-sm text-[#A1A1AA]">
              <li>
                <button onClick={() => setLegalModal('privacy')} className="hover:text-[#C084FC]">
                  Privacy Policy
                </button>
              </li>
              <li>
                <button onClick={() => setLegalModal('terms')} className="hover:text-[#C084FC]">
                  Terms of Service
                </button>
              </li>
              <li><Link to="/login" className="hover:text-[#C084FC]">Creator Sign In</Link></li>
              <li><Link to="/register" className="hover:text-[#C084FC]">Create Account</Link></li>
            </ul>
          </div>
        </div>

        <div className="mt-10 flex flex-col items-center justify-between gap-4 border-t border-white/10 pt-6 text-xs text-[#A1A1AA] sm:flex-row">
          <p>&copy; {new Date().getFullYear()} VIDORA AI. All rights reserved.</p>
          <p>Create. Imagine. Animate.</p>
        </div>
      </div>

      {legalModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4 backdrop-blur-sm">
          <div className="vidora-card relative max-h-[80vh] w-full max-w-xl overflow-y-auto rounded-2xl p-6">
            <button
              onClick={() => setLegalModal(null)}
              aria-label="Close legal modal"
              className="absolute right-4 top-4 rounded-lg p-1.5 text-[#A1A1AA] hover:bg-white/5 hover:text-[#F8FAFC]"
            >
              <X className="h-5 w-5" />
            </button>
            <h2 className="font-display text-xl font-bold text-[#F8FAFC]">
              {legalModal === 'privacy' ? 'Privacy Policy' : 'Terms of Service'}
            </h2>
            <div className="mt-4 space-y-3 text-sm leading-relaxed text-[#A1A1AA]">
              {legalModal === 'privacy' ? (
                <>
                  <p>
                    VIDORA AI stores uploaded source images and generated videos in private, access-controlled storage
                    buckets scoped strictly to your authenticated user identity.
                  </p>
                  <p>
                    Temporary uploaded source assets are automatically purged according to our configurable retention
                    policy. We never sell personal data or expose private media through permanent public URLs.
                  </p>
                </>
              ) : (
                <>
                  <p>
                    By using VIDORA AI, you agree to comply with applicable laws and avoid generating harmful,
                    non-consensual, or infringing media.
                  </p>
                  <p>
                    Free-tier generation quotas are subject to daily limits, concurrency caps, and storage allocations
                    configured by platform administrators.
                  </p>
                </>
              )}
            </div>
          </div>
        </div>
      )}
    </footer>
  );
};
