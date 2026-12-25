import React, { useEffect, useState } from 'react';
import { Download, Film, Sparkles } from 'lucide-react';
import { apiRequest, fetchAuthorizedBlobUrl } from '../lib/apiClient';
import type { GeneratedVideo } from '../types/api';
import { useToast } from '../context/ToastContext';

export const ProtectedVideoPlayer: React.FC<{ video: GeneratedVideo }> = ({ video }) => {
  const [blobUrl, setBlobUrl] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [downloading, setDownloading] = useState(false);
  const { showToast } = useToast();

  useEffect(() => {
    let active = true;
    let createdUrl: string | null = null;
    setLoading(true);
    fetchAuthorizedBlobUrl(video.streamUrl)
      .then((url) => {
        createdUrl = url;
        if (active) setBlobUrl(url);
      })
      .catch(() => {
        if (active) showToast('error', 'Failed to load video stream');
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
      if (createdUrl) URL.revokeObjectURL(createdUrl);
    };
  }, [video.streamUrl, showToast]);

  const handleDownload = async () => {
    setDownloading(true);
    try {
      const info = await apiRequest<{ downloadUrl: string; signedExternal: boolean }>(`/videos/${video.id}/download`);
      if (info.data.signedExternal) {
        window.open(info.data.downloadUrl, '_blank', 'noopener,noreferrer');
      } else {
        const url = await fetchAuthorizedBlobUrl(info.data.downloadUrl);
        const a = document.createElement('a');
        a.href = url;
        a.download = `vidora-${video.id}.mp4`;
        document.body.appendChild(a);
        a.click();
        a.remove();
        setTimeout(() => URL.revokeObjectURL(url), 5000);
      }
      showToast('success', 'Download started');
    } catch (err) {
      showToast('error', 'Download failed', err instanceof Error ? err.message : undefined);
    } finally {
      setDownloading(false);
    }
  };

  return (
    <div className="vidora-card overflow-hidden rounded-2xl">
      {video.demoOutput && (
        <div className="flex items-center gap-2 border-b border-amber-500/20 bg-amber-500/10 px-4 py-2 text-xs font-medium text-amber-300">
          <Sparkles className="h-3.5 w-3.5" />
          Development Demo Output — Sample MP4 rendered via FFmpeg (Not AI-generated)
        </div>
      )}

      <div className="relative aspect-video bg-black">
        {loading ? (
          <div className="flex h-full items-center justify-center text-sm text-[#A1A1AA]">
            <div className="h-8 w-8 animate-spin rounded-full border-2 border-[#9333EA] border-t-transparent" />
          </div>
        ) : blobUrl ? (
          <video src={blobUrl} controls playsInline className="h-full w-full object-contain" />
        ) : (
          <div className="flex h-full flex-col items-center justify-center text-sm text-[#A1A1AA]">
            <Film className="mb-2 h-8 w-8 text-[#9333EA]" />
            Video preview unavailable
          </div>
        )}
      </div>

      <div className="flex flex-wrap items-center justify-between gap-3 border-t border-white/10 px-4 py-3">
        <div className="flex flex-wrap items-center gap-3 text-xs text-[#A1A1AA]">
          <span>{video.width}x{video.height}</span>
          <span>•</span>
          <span>{video.aspectRatio}</span>
          <span>•</span>
          <span>{video.durationSeconds.toFixed(1)}s</span>
          <span>•</span>
          <span>{(video.fileSizeBytes / (1024 * 1024)).toFixed(2)} MB</span>
        </div>
        <button
          onClick={handleDownload}
          disabled={downloading}
          className="vidora-btn-primary inline-flex items-center gap-2 rounded-xl px-4 py-2 text-xs font-semibold"
        >
          <Download className="h-3.5 w-3.5" />
          {downloading ? 'Preparing...' : 'Download MP4'}
        </button>
      </div>
    </div>
  );
};
