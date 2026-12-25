import React, { useEffect, useMemo, useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import {
  AlertTriangle,
  FlaskConical,
  RefreshCw,
  Sparkles,
  Square,
  Wand2,
} from 'lucide-react';
import { AppShell } from '../../components/AppShell';
import { StatusBadge } from '../../components/StatusBadge';
import { ProtectedVideoPlayer } from '../../components/ProtectedVideoPlayer';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import { API_BASE_URL, apiRequest, getAccessToken } from '../../lib/apiClient';
import type { GenerationJob, ProvidersOverview } from '../../types/api';

export const TextToVideoStudioPage: React.FC = () => {
  const [searchParams] = useSearchParams();
  const { quota, refreshMe } = useAuth();
  const { showToast } = useToast();

  const [projectTitle, setProjectTitle] = useState('');
  const [prompt, setPrompt] = useState(searchParams.get('prompt') || '');
  const [style, setStyle] = useState(searchParams.get('style') || 'cinematic');
  const [aspectRatio, setAspectRatio] = useState(searchParams.get('aspectRatio') || '16:9');
  const [durationSeconds, setDurationSeconds] = useState(5);
  const [quality, setQuality] = useState('720p');
  const [selectedProvider, setSelectedProvider] = useState('auto');
  const [useDemoMode, setUseDemoMode] = useState(false);

  const [overview, setOverview] = useState<ProvidersOverview | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [activeJob, setActiveJob] = useState<GenerationJob | null>(null);
  const eventSourceRef = useRef<EventSource | null>(null);

  useEffect(() => {
    apiRequest<ProvidersOverview>('/providers', { auth: false })
      .then((res) => {
        setOverview(res.data);
        if (!res.data.externalProviderConfigured && res.data.demoModeAvailable) {
          setUseDemoMode(true);
        }
      })
      .catch(() => {});

    return () => {
      eventSourceRef.current?.close();
    };
  }, []);

  const effectiveCapabilities = useMemo(() => {
    if (!overview) return null;
    if (useDemoMode) {
      return overview.providers.find((p) => p.id === 'demo') || null;
    }
    if (selectedProvider !== 'auto') {
      return overview.providers.find((p) => p.id === selectedProvider) || null;
    }
    return (
      overview.providers.find((p) => p.id === overview.activeProviderId) ||
      overview.providers.find((p) => !p.demoOnly) ||
      null
    );
  }, [overview, selectedProvider, useDemoMode]);

  const subscribeToJob = async (jobId: string) => {
    eventSourceRef.current?.close();
    const token = await getAccessToken();
    const base = API_BASE_URL.startsWith('http') ? API_BASE_URL : `${window.location.origin}${API_BASE_URL}`;
    const url = `${base}/jobs/${jobId}/stream${token ? `?token=${encodeURIComponent(token)}` : ''}`;
    const es = new EventSource(url);
    eventSourceRef.current = es;

    es.addEventListener('job-update', (evt) => {
      const updated = JSON.parse((evt as MessageEvent).data) as GenerationJob;
      setActiveJob(updated);
      if (updated.status === 'COMPLETED') {
        showToast('success', 'Video generation complete');
        refreshMe();
        es.close();
      } else if (updated.status === 'FAILED') {
        showToast('error', 'Generation failed', updated.errorMessage || undefined);
        es.close();
      } else if (updated.status === 'CANCELLED') {
        es.close();
      }
    });

    es.onerror = () => {
      es.close();
      // Fallback status fetch
      apiRequest<GenerationJob>(`/jobs/${jobId}`)
        .then((res) => setActiveJob(res.data))
        .catch(() => {});
    };
  };

  const submitGeneration = async (forceDemoMode?: boolean) => {
    const demoFlag = forceDemoMode ?? useDemoMode;
    if (prompt.trim().length < 5) {
      showToast('error', 'Prompt is too short', 'Enter at least 5 characters describing your scene.');
      return;
    }
    setSubmitting(true);
    try {
      const idemKey = crypto.randomUUID();
      const res = await apiRequest<GenerationJob>('/generation/text-to-video', {
        method: 'POST',
        headers: { 'Idempotency-Key': idemKey },
        body: JSON.stringify({
          projectTitle: projectTitle.trim() || undefined,
          prompt: prompt.trim(),
          style,
          aspectRatio,
          durationSeconds,
          quality,
          providerId: demoFlag ? 'demo' : selectedProvider,
          demoMode: demoFlag,
          idempotencyKey: idemKey,
        }),
      });
      setActiveJob(res.data);
      showToast('info', 'Job queued', 'Streaming real-time render progress...');
      refreshMe();
      await subscribeToJob(res.data.id);
    } catch (err) {
      showToast('error', 'Could not start generation', err instanceof Error ? err.message : undefined);
    } finally {
      setSubmitting(false);
    }
  };

  const handleGenerate = async (e: React.FormEvent) => {
    e.preventDefault();
    await submitGeneration();
  };

  const handleCancel = async () => {
    if (!activeJob) return;
    try {
      const res = await apiRequest<GenerationJob>(`/jobs/${activeJob.id}/cancel`, { method: 'POST' });
      setActiveJob(res.data);
      eventSourceRef.current?.close();
      showToast('info', 'Job cancelled');
    } catch (err) {
      showToast('error', 'Cancel failed', err instanceof Error ? err.message : undefined);
    }
  };

  const handleRetry = async () => {
    if (!activeJob) return;
    try {
      const res = await apiRequest<GenerationJob>(`/jobs/${activeJob.id}/retry`, { method: 'POST' });
      setActiveJob(res.data);
      await subscribeToJob(res.data.id);
      showToast('info', 'Job re-queued');
    } catch (err) {
      showToast('error', 'Retry failed', err instanceof Error ? err.message : undefined);
    }
  };

  return (
    <AppShell
      title="Text-to-Video Studio"
      subtitle="Transform detailed text prompts into normalized MP4 videos."
    >
      {/* Provider Configuration Status Banner */}
      {overview && !overview.externalProviderConfigured && (
        <div className="mb-6 rounded-2xl border border-amber-500/30 bg-amber-500/10 p-4 text-sm text-amber-200">
          <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
            <div className="flex items-start gap-3">
              <AlertTriangle className="mt-0.5 h-5 w-5 shrink-0 text-amber-400" />
              <div>
                <p className="font-semibold">No External AI Video Provider Configured</p>
                <p className="mt-0.5 text-xs text-amber-200/80">{overview.configurationGuidance}</p>
              </div>
            </div>
            {overview.demoModeAvailable && (
              <label className="inline-flex shrink-0 cursor-pointer items-center gap-2 rounded-xl border border-amber-400/40 bg-[#09090F] px-3 py-2 text-xs font-semibold text-amber-300">
                <input
                  type="checkbox"
                  checked={useDemoMode}
                  onChange={(e) => setUseDemoMode(e.target.checked)}
                  className="accent-[#9333EA]"
                />
                <FlaskConical className="h-3.5 w-3.5" />
                Dev Demo Mode (Non-AI)
              </label>
            )}
          </div>
        </div>
      )}

      <div className="grid gap-6 lg:grid-cols-5">
        {/* Form Controls */}
        <form onSubmit={handleGenerate} className="vidora-card space-y-5 rounded-3xl p-6 lg:col-span-2">
          <div>
            <label className="mb-1.5 block text-xs font-medium text-[#A1A1AA]">Project Title (optional)</label>
            <input
              type="text"
              maxLength={160}
              value={projectTitle}
              onChange={(e) => setProjectTitle(e.target.value)}
              placeholder="e.g. Neon Observatory Opening Shot"
              className="w-full rounded-xl border border-white/10 bg-[#09090F] px-3.5 py-2.5 text-sm text-[#F8FAFC] focus:border-[#C084FC] focus:outline-none"
            />
          </div>

          <div>
            <div className="mb-1.5 flex items-center justify-between">
              <label className="text-xs font-medium text-[#A1A1AA]">Scene Prompt</label>
              <span className="font-mono text-[11px] text-[#A1A1AA]">{prompt.length}/2000</span>
            </div>
            <textarea
              required
              minLength={5}
              maxLength={2000}
              rows={5}
              value={prompt}
              onChange={(e) => setPrompt(e.target.value)}
              placeholder="Describe subject, lighting, camera motion, atmosphere..."
              className="w-full rounded-xl border border-white/10 bg-[#09090F] px-3.5 py-2.5 text-sm text-[#F8FAFC] focus:border-[#C084FC] focus:outline-none"
            />
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="mb-1.5 block text-xs font-medium text-[#A1A1AA]">Style</label>
              <select
                value={style}
                onChange={(e) => setStyle(e.target.value)}
                className="w-full rounded-xl border border-white/10 bg-[#09090F] px-3 py-2.5 text-sm text-[#F8FAFC] focus:border-[#C084FC] focus:outline-none"
              >
                {(effectiveCapabilities?.supportedStyles || ['cinematic', 'realistic', 'anime', 'cartoon']).map((s) => (
                  <option key={s} value={s}>
                    {s.charAt(0).toUpperCase() + s.slice(1)}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="mb-1.5 block text-xs font-medium text-[#A1A1AA]">Aspect Ratio</label>
              <select
                value={aspectRatio}
                onChange={(e) => setAspectRatio(e.target.value)}
                className="w-full rounded-xl border border-white/10 bg-[#09090F] px-3 py-2.5 text-sm text-[#F8FAFC] focus:border-[#C084FC] focus:outline-none"
              >
                {(effectiveCapabilities?.supportedAspectRatios || ['16:9', '9:16', '1:1']).map((ar) => (
                  <option key={ar} value={ar}>
                    {ar}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="mb-1.5 block text-xs font-medium text-[#A1A1AA]">Duration</label>
              <select
                value={durationSeconds}
                onChange={(e) => setDurationSeconds(Number(e.target.value))}
                className="w-full rounded-xl border border-white/10 bg-[#09090F] px-3 py-2.5 text-sm text-[#F8FAFC] focus:border-[#C084FC] focus:outline-none"
              >
                {(effectiveCapabilities?.supportedDurations || [4, 5, 8]).map((d) => (
                  <option key={d} value={d}>
                    {d} seconds
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="mb-1.5 block text-xs font-medium text-[#A1A1AA]">Quality</label>
              <select
                value={quality}
                onChange={(e) => setQuality(e.target.value)}
                className="w-full rounded-xl border border-white/10 bg-[#09090F] px-3 py-2.5 text-sm text-[#F8FAFC] focus:border-[#C084FC] focus:outline-none"
              >
                {(effectiveCapabilities?.supportedQualities || ['480p', '720p']).map((q) => (
                  <option key={q} value={q}>
                    {q}
                  </option>
                ))}
              </select>
            </div>
          </div>

          {overview?.externalProviderConfigured && (
            <div>
              <label className="mb-1.5 block text-xs font-medium text-[#A1A1AA]">AI Provider</label>
              <select
                value={useDemoMode ? 'demo' : selectedProvider}
                onChange={(e) => {
                  if (activeJob?.status === 'FAILED' || activeJob?.status === 'CANCELLED') {
                    setActiveJob(null);
                  }
                  if (e.target.value === 'demo') {
                    setUseDemoMode(true);
                  } else {
                    setUseDemoMode(false);
                    setSelectedProvider(e.target.value);
                  }
                }}
                className="w-full rounded-xl border border-white/10 bg-[#09090F] px-3 py-2.5 text-sm text-[#F8FAFC] focus:border-[#C084FC] focus:outline-none"
              >
                <option value="auto">Auto (Configured Default)</option>
                {overview.providers
                  .filter((p) => !p.demoOnly && p.configured)
                  .map((p) => (
                    <option key={p.id} value={p.id}>
                      {p.displayName}
                    </option>
                  ))}
                {overview.demoModeAvailable && (
                  <option value="demo">Development Demo Mode (Non-AI FFmpeg Sample)</option>
                )}
              </select>
            </div>
          )}

          <div className="rounded-xl border border-white/10 bg-[#09090F] px-3.5 py-2.5 text-xs text-[#A1A1AA]">
            Quota cost: <span className="font-semibold text-[#C084FC]">1 Text-to-Video credit</span> • Remaining today:{' '}
            <span className="font-semibold text-[#F8FAFC]">
              {quota ? Math.max(0, quota.dailyT2vLimit - quota.dailyT2vUsed) : 5}
            </span>
          </div>

          <button
            type="submit"
            disabled={submitting || (!overview?.externalProviderConfigured && !useDemoMode)}
            className="vidora-btn-primary inline-flex w-full items-center justify-center gap-2 rounded-xl px-5 py-3 text-sm font-semibold"
          >
            <Wand2 className="h-4 w-4" />
            {submitting
              ? 'Queueing Job...'
              : useDemoMode
              ? 'Render Demo Sample (Non-AI)'
              : 'Generate Video'}
          </button>
        </form>

        {/* Live Status & Video Output */}
        <div className="space-y-6 lg:col-span-3">
          {!activeJob ? (
            <div className="vidora-card flex min-h-[380px] flex-col items-center justify-center rounded-3xl p-8 text-center">
              <div className="flex h-16 w-16 items-center justify-center rounded-2xl border border-[#C084FC]/30 bg-[#9333EA]/15 text-[#C084FC]">
                <Sparkles className="h-8 w-8" />
              </div>
              <h2 className="mt-4 font-display text-xl font-semibold">Studio Preview Monitor</h2>
              <p className="mt-2 max-w-md text-sm text-[#A1A1AA]">
                Configure your prompt, style, and aspect ratio on the left, then submit to watch real-time queue and
                FFmpeg rendering progress here.
              </p>
            </div>
          ) : (
            <div className="space-y-5">
              <div className="vidora-card rounded-3xl p-6">
                <div className="flex flex-wrap items-center justify-between gap-3">
                  <div>
                    <p className="font-mono text-xs text-[#A1A1AA]">JOB {activeJob.id}</p>
                    <h3 className="mt-1 font-display text-lg font-semibold text-[#F8FAFC]">
                      {activeJob.stageMessage || 'Processing...'}
                    </h3>
                  </div>
                  <StatusBadge status={activeJob.status} />
                </div>

                <div className="mt-4 h-2.5 overflow-hidden rounded-full bg-white/10">
                  <div
                    className="h-full rounded-full bg-gradient-to-r from-[#9333EA] to-[#C084FC] transition-all duration-300"
                    style={{ width: `${activeJob.progressPercent}%` }}
                  />
                </div>
                <div className="mt-2 flex items-center justify-between font-mono text-xs text-[#A1A1AA]">
                  <span>
                    Provider: {activeJob.providerId} {activeJob.demoMode ? '(DEV DEMO)' : ''}
                  </span>
                  <span>{activeJob.progressPercent}%</span>
                </div>

                {activeJob.errorMessage && (
                  <div className="mt-4 rounded-xl border border-rose-500/30 bg-rose-500/10 p-3 text-xs text-rose-300">
                    {activeJob.errorMessage}
                  </div>
                )}

                <div className="mt-4 flex flex-wrap gap-2">
                  {(activeJob.status === 'QUEUED' ||
                    activeJob.status === 'PROCESSING' ||
                    activeJob.status === 'RENDERING') && (
                    <button
                      onClick={handleCancel}
                      className="inline-flex items-center gap-1.5 rounded-xl border border-white/10 px-3.5 py-2 text-xs font-semibold text-[#F8FAFC] hover:bg-white/5"
                    >
                      <Square className="h-3.5 w-3.5" /> Cancel Job
                    </button>
                  )}
                  {(activeJob.status === 'FAILED' || activeJob.status === 'CANCELLED') && (
                    <>
                      <button
                        onClick={handleRetry}
                        className="vidora-btn-primary inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold"
                      >
                        <RefreshCw className="h-3.5 w-3.5" /> Retry Generation
                      </button>
                      {overview?.demoModeAvailable && !useDemoMode && (
                        <button
                          onClick={() => {
                            setUseDemoMode(true);
                            submitGeneration(true);
                          }}
                          className="inline-flex items-center gap-1.5 rounded-xl border border-amber-400/40 bg-amber-500/10 px-4 py-2 text-xs font-semibold text-amber-300 hover:bg-amber-500/20"
                        >
                          <FlaskConical className="h-3.5 w-3.5" /> Run in Dev Demo Mode (Non-AI)
                        </button>
                      )}
                    </>
                  )}
                </div>
              </div>

              {activeJob.video && <ProtectedVideoPlayer video={activeJob.video} />}
            </div>
          )}
        </div>
      </div>
    </AppShell>
  );
};
