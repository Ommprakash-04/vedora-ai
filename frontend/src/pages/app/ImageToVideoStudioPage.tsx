import React, { useEffect, useRef, useState } from 'react';
import {
  AlertTriangle,
  FlaskConical,
  ImagePlus,
  RefreshCw,
  Square,
  Upload,
  Wand2,
} from 'lucide-react';
import { AppShell } from '../../components/AppShell';
import { StatusBadge } from '../../components/StatusBadge';
import { ProtectedVideoPlayer } from '../../components/ProtectedVideoPlayer';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import { API_BASE_URL, apiRequest, getAccessToken } from '../../lib/apiClient';
import type { GenerationJob, PageResponse, ProvidersOverview, UploadedAsset } from '../../types/api';

const ALLOWED_TYPES = ['image/jpeg', 'image/png', 'image/webp'];
const MAX_SIZE_BYTES = 10 * 1024 * 1024;

export const ImageToVideoStudioPage: React.FC = () => {
  const { quota, refreshMe } = useAuth();
  const { showToast } = useToast();

  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [localPreview, setLocalPreview] = useState<string | null>(null);
  const [uploadedAsset, setUploadedAsset] = useState<UploadedAsset | null>(null);
  const [uploading, setUploading] = useState(false);

  const [projectTitle, setProjectTitle] = useState('');
  const [prompt, setPrompt] = useState('');
  const [motionIntensity, setMotionIntensity] = useState<'subtle' | 'moderate' | 'dynamic'>('moderate');
  const [aspectRatio, setAspectRatio] = useState('16:9');
  const [durationSeconds, setDurationSeconds] = useState(5);
  const [quality, setQuality] = useState('720p');
  const [selectedProvider, setSelectedProvider] = useState('auto');
  const [useDemoMode, setUseDemoMode] = useState(false);

  const [overview, setOverview] = useState<ProvidersOverview | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [activeJob, setActiveJob] = useState<GenerationJob | null>(null);
  const [recentI2vJobs, setRecentI2vJobs] = useState<GenerationJob[]>([]);
  const eventSourceRef = useRef<EventSource | null>(null);

  const loadHistory = () => {
    apiRequest<PageResponse<GenerationJob>>('/jobs?page=0&size=10')
      .then((res) => setRecentI2vJobs(res.data.items.filter((j) => j.jobType === 'IMAGE_TO_VIDEO')))
      .catch(() => {});
  };

  useEffect(() => {
    apiRequest<ProvidersOverview>('/providers', { auth: false })
      .then((res) => {
        setOverview(res.data);
        if (!res.data.externalProviderConfigured && res.data.demoModeAvailable) {
          setUseDemoMode(true);
        }
      })
      .catch(() => {});
    loadHistory();
    return () => {
      eventSourceRef.current?.close();
    };
  }, []);

  const handleFilePick = async (file: File | undefined) => {
    if (!file) return;
    if (!ALLOWED_TYPES.includes(file.type)) {
      showToast('error', 'Unsupported file format', 'Please choose a JPG, PNG, or WebP image.');
      return;
    }
    if (file.size > MAX_SIZE_BYTES) {
      showToast('error', 'File too large', 'Maximum image size is 10 MB.');
      return;
    }

    setSelectedFile(file);
    setLocalPreview(URL.createObjectURL(file));
    setUploading(true);
    try {
      const formData = new FormData();
      formData.append('file', file);
      const res = await apiRequest<UploadedAsset>('/assets/upload', {
        method: 'POST',
        body: formData,
      });
      setUploadedAsset(res.data);
      showToast('success', 'Image uploaded to private vault');
      refreshMe();
    } catch (err) {
      setUploadedAsset(null);
      showToast('error', 'Upload failed', err instanceof Error ? err.message : undefined);
    } finally {
      setUploading(false);
    }
  };

  const subscribeToJob = async (jobId: string) => {
    eventSourceRef.current?.close();
    const token = await getAccessToken();
    const base = API_BASE_URL.startsWith('http') ? API_BASE_URL : `${window.location.origin}${API_BASE_URL}`;
    const es = new EventSource(`${base}/jobs/${jobId}/stream${token ? `?token=${encodeURIComponent(token)}` : ''}`);
    eventSourceRef.current = es;

    es.addEventListener('job-update', (evt) => {
      const updated = JSON.parse((evt as MessageEvent).data) as GenerationJob;
      setActiveJob(updated);
      if (updated.status === 'COMPLETED') {
        showToast('success', 'Image animation complete');
        refreshMe();
        loadHistory();
        es.close();
      } else if (updated.status === 'FAILED' || updated.status === 'CANCELLED') {
        loadHistory();
        es.close();
      }
    });

    es.onerror = () => {
      es.close();
    };
  };

  const handleGenerate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!uploadedAsset) {
      showToast('error', 'Source image required', 'Upload a JPG, PNG, or WebP image first.');
      return;
    }
    if (prompt.trim().length < 3) {
      showToast('error', 'Animation prompt required', 'Describe how the image should move.');
      return;
    }

    setSubmitting(true);
    try {
      const idemKey = crypto.randomUUID();
      const res = await apiRequest<GenerationJob>('/generation/image-to-video', {
        method: 'POST',
        headers: { 'Idempotency-Key': idemKey },
        body: JSON.stringify({
          projectTitle: projectTitle.trim() || undefined,
          assetId: uploadedAsset.id,
          prompt: prompt.trim(),
          motionIntensity,
          aspectRatio,
          durationSeconds,
          quality,
          providerId: useDemoMode ? 'demo' : selectedProvider,
          demoMode: useDemoMode,
          idempotencyKey: idemKey,
        }),
      });
      setActiveJob(res.data);
      refreshMe();
      loadHistory();
      await subscribeToJob(res.data.id);
    } catch (err) {
      showToast('error', 'Generation failed', err instanceof Error ? err.message : undefined);
    } finally {
      setSubmitting(false);
    }
  };

  const handleCancel = async () => {
    if (!activeJob) return;
    const res = await apiRequest<GenerationJob>(`/jobs/${activeJob.id}/cancel`, { method: 'POST' });
    setActiveJob(res.data);
    eventSourceRef.current?.close();
  };

  const handleRetry = async () => {
    if (!activeJob) return;
    const res = await apiRequest<GenerationJob>(`/jobs/${activeJob.id}/retry`, { method: 'POST' });
    setActiveJob(res.data);
    await subscribeToJob(res.data.id);
  };

  return (
    <AppShell
      title="Image-to-Video Studio"
      subtitle="Upload a private reference frame and direct camera and subject motion."
    >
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
        <form onSubmit={handleGenerate} className="vidora-card space-y-5 rounded-3xl p-6 lg:col-span-2">
          <div>
            <label className="mb-2 block text-xs font-medium text-[#A1A1AA]">Source Image (JPG, PNG, WebP • Max 10 MB)</label>
            <label className="flex cursor-pointer flex-col items-center justify-center rounded-2xl border border-dashed border-[#C084FC]/40 bg-[#09090F] p-5 text-center transition hover:border-[#C084FC]">
              {localPreview ? (
                <img src={localPreview} alt="Upload preview" className="max-h-44 rounded-xl object-contain" />
              ) : (
                <>
                  <Upload className="h-7 w-7 text-[#C084FC]" />
                  <p className="mt-2 text-xs font-medium text-[#F8FAFC]">Click to select an image</p>
                  <p className="mt-1 text-[11px] text-[#A1A1AA]">Stored privately in Supabase Storage</p>
                </>
              )}
              <input
                type="file"
                accept="image/jpeg,image/png,image/webp"
                onChange={(e) => handleFilePick(e.target.files?.[0])}
                className="hidden"
              />
            </label>
            {uploading && <p className="mt-2 text-xs text-[#C084FC]">Uploading securely...</p>}
            {selectedFile && uploadedAsset && (
              <p className="mt-2 text-xs text-emerald-400">
                Ready: {uploadedAsset.originalFilename} ({(uploadedAsset.fileSizeBytes / 1024).toFixed(0)} KB)
              </p>
            )}
          </div>

          <div>
            <label className="mb-1.5 block text-xs font-medium text-[#A1A1AA]">Project Title (optional)</label>
            <input
              type="text"
              maxLength={160}
              value={projectTitle}
              onChange={(e) => setProjectTitle(e.target.value)}
              placeholder="e.g. Character Portrait Motion"
              className="w-full rounded-xl border border-white/10 bg-[#09090F] px-3.5 py-2.5 text-sm text-[#F8FAFC] focus:border-[#C084FC] focus:outline-none"
            />
          </div>

          <div>
            <label className="mb-1.5 block text-xs font-medium text-[#A1A1AA]">Animation Prompt</label>
            <textarea
              required
              minLength={3}
              maxLength={2000}
              rows={3}
              value={prompt}
              onChange={(e) => setPrompt(e.target.value)}
              placeholder="Slow camera push-in, glowing embers drifting across the foreground..."
              className="w-full rounded-xl border border-white/10 bg-[#09090F] px-3.5 py-2.5 text-sm text-[#F8FAFC] focus:border-[#C084FC] focus:outline-none"
            />
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="mb-1.5 block text-xs font-medium text-[#A1A1AA]">Motion Intensity</label>
              <select
                value={motionIntensity}
                onChange={(e) => setMotionIntensity(e.target.value as 'subtle' | 'moderate' | 'dynamic')}
                className="w-full rounded-xl border border-white/10 bg-[#09090F] px-3 py-2.5 text-sm text-[#F8FAFC] focus:border-[#C084FC] focus:outline-none"
              >
                <option value="subtle">Subtle</option>
                <option value="moderate">Moderate</option>
                <option value="dynamic">Dynamic</option>
              </select>
            </div>
            <div>
              <label className="mb-1.5 block text-xs font-medium text-[#A1A1AA]">Aspect Ratio</label>
              <select
                value={aspectRatio}
                onChange={(e) => setAspectRatio(e.target.value)}
                className="w-full rounded-xl border border-white/10 bg-[#09090F] px-3 py-2.5 text-sm text-[#F8FAFC] focus:border-[#C084FC] focus:outline-none"
              >
                <option value="16:9">16:9</option>
                <option value="9:16">9:16</option>
                <option value="1:1">1:1</option>
              </select>
            </div>
            <div>
              <label className="mb-1.5 block text-xs font-medium text-[#A1A1AA]">Duration</label>
              <select
                value={durationSeconds}
                onChange={(e) => setDurationSeconds(Number(e.target.value))}
                className="w-full rounded-xl border border-white/10 bg-[#09090F] px-3 py-2.5 text-sm text-[#F8FAFC] focus:border-[#C084FC] focus:outline-none"
              >
                <option value={4}>4 seconds</option>
                <option value={5}>5 seconds</option>
                <option value={8}>8 seconds</option>
              </select>
            </div>
            <div>
              <label className="mb-1.5 block text-xs font-medium text-[#A1A1AA]">Quality</label>
              <select
                value={quality}
                onChange={(e) => setQuality(e.target.value)}
                className="w-full rounded-xl border border-white/10 bg-[#09090F] px-3 py-2.5 text-sm text-[#F8FAFC] focus:border-[#C084FC] focus:outline-none"
              >
                <option value="480p">480p</option>
                <option value="720p">720p</option>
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
            Remaining I2V quota today:{' '}
            <span className="font-semibold text-[#F8FAFC]">
              {quota ? Math.max(0, quota.dailyI2vLimit - quota.dailyI2vUsed) : 5}
            </span>
          </div>

          <button
            type="submit"
            disabled={submitting || uploading || !uploadedAsset || (!overview?.externalProviderConfigured && !useDemoMode)}
            className="vidora-btn-primary inline-flex w-full items-center justify-center gap-2 rounded-xl px-5 py-3 text-sm font-semibold"
          >
            <Wand2 className="h-4 w-4" />
            {submitting ? 'Queueing...' : useDemoMode ? 'Animate Demo Sample (Non-AI)' : 'Animate Image'}
          </button>
        </form>

        <div className="space-y-6 lg:col-span-3">
          {!activeJob ? (
            <div className="vidora-card flex min-h-[300px] flex-col items-center justify-center rounded-3xl p-8 text-center">
              <div className="flex h-14 w-14 items-center justify-center rounded-2xl bg-[#9333EA]/15 text-[#C084FC]">
                <ImagePlus className="h-7 w-7" />
              </div>
              <h2 className="mt-4 font-display text-xl font-semibold">Image Animation Monitor</h2>
              <p className="mt-2 max-w-md text-sm text-[#A1A1AA]">
                Upload a reference image and enter an animation prompt to preview live rendering progress.
              </p>
            </div>
          ) : (
            <div className="space-y-4">
              <div className="vidora-card rounded-3xl p-6">
                <div className="flex items-center justify-between">
                  <div>
                    <p className="font-mono text-xs text-[#A1A1AA]">JOB {activeJob.id}</p>
                    <h3 className="mt-1 font-display text-lg font-semibold">{activeJob.stageMessage}</h3>
                  </div>
                  <StatusBadge status={activeJob.status} />
                </div>
                <div className="mt-4 h-2.5 overflow-hidden rounded-full bg-white/10">
                  <div
                    className="h-full rounded-full bg-gradient-to-r from-[#9333EA] to-[#C084FC] transition-all"
                    style={{ width: `${activeJob.progressPercent}%` }}
                  />
                </div>
                {activeJob.errorMessage && (
                  <p className="mt-3 text-xs text-rose-300">{activeJob.errorMessage}</p>
                )}
                <div className="mt-4 flex gap-2">
                  {(activeJob.status === 'QUEUED' ||
                    activeJob.status === 'PROCESSING' ||
                    activeJob.status === 'RENDERING') && (
                    <button
                      onClick={handleCancel}
                      className="inline-flex items-center gap-1.5 rounded-xl border border-white/10 px-3.5 py-2 text-xs font-semibold"
                    >
                      <Square className="h-3.5 w-3.5" /> Cancel
                    </button>
                  )}
                  {(activeJob.status === 'FAILED' || activeJob.status === 'CANCELLED') && (
                    <button
                      onClick={handleRetry}
                      className="vidora-btn-primary inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold"
                    >
                      <RefreshCw className="h-3.5 w-3.5" /> Retry
                    </button>
                  )}
                </div>
              </div>

              {activeJob.video && <ProtectedVideoPlayer video={activeJob.video} />}
            </div>
          )}

          {/* Project I2V History */}
          <div className="vidora-card rounded-3xl p-5">
            <h3 className="font-display text-base font-semibold">Recent Image-to-Video Jobs</h3>
            {recentI2vJobs.length === 0 ? (
              <p className="mt-3 text-xs text-[#A1A1AA]">No image-to-video generations yet.</p>
            ) : (
              <div className="mt-3 space-y-2">
                {recentI2vJobs.slice(0, 5).map((j) => (
                  <button
                    key={j.id}
                    onClick={() => setActiveJob(j)}
                    className="flex w-full items-center justify-between rounded-xl border border-white/5 bg-[#09090F] px-3.5 py-2.5 text-left text-xs hover:border-[#C084FC]/30"
                  >
                    <span className="max-w-xs truncate font-medium text-[#F8FAFC]">{j.prompt}</span>
                    <StatusBadge status={j.status} />
                  </button>
                ))}
              </div>
            )}
          </div>
        </div>
      </div>
    </AppShell>
  );
};
