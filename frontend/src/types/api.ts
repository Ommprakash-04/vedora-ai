export interface ApiResponse<T> {
  success: boolean;
  data: T;
  message?: string;
  timestamp: string;
}

export interface ApiErrorResponse {
  success: false;
  code: string;
  message: string;
  fieldErrors?: Record<string, string>;
  requestId?: string;
  timestamp: string;
}

export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface UserProfile {
  id: string;
  email: string;
  fullName: string;
  avatarUrl?: string | null;
  role: 'USER' | 'ADMIN';
  status: 'ACTIVE' | 'SUSPENDED';
  emailVerified: boolean;
  lastActiveAt?: string;
  createdAt: string;
}

export interface QuotaSummary {
  dailyT2vLimit: number;
  dailyT2vUsed: number;
  dailyI2vLimit: number;
  dailyI2vUsed: number;
  maxConcurrentJobs: number;
  activeConcurrentJobs: number;
  maxStorageBytes: number;
  usedStorageBytes: number;
}

export type ProjectType = 'TEXT_TO_VIDEO' | 'IMAGE_TO_VIDEO' | 'COMPOSITE';
export type JobStatus = 'DRAFT' | 'QUEUED' | 'PROCESSING' | 'RENDERING' | 'COMPLETED' | 'FAILED' | 'CANCELLED';

export interface Project {
  id: string;
  title: string;
  description?: string | null;
  projectType: ProjectType;
  latestStatus: JobStatus;
  thumbnailUrl?: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface GeneratedVideo {
  id: string;
  projectId: string;
  jobId: string;
  mimeType: string;
  fileSizeBytes: number;
  durationSeconds: number;
  width: number;
  height: number;
  aspectRatio: string;
  hasAudio: boolean;
  demoOutput: boolean;
  streamUrl: string;
  thumbnailUrl?: string | null;
  createdAt: string;
}

export interface GenerationJob {
  id: string;
  projectId: string;
  sourceAssetId?: string | null;
  jobType: 'TEXT_TO_VIDEO' | 'IMAGE_TO_VIDEO';
  providerId: string;
  providerJobId?: string | null;
  demoMode: boolean;
  prompt: string;
  style?: string | null;
  aspectRatio: string;
  durationSeconds: number;
  quality: string;
  motionIntensity?: string | null;
  status: JobStatus;
  progressPercent: number;
  stageMessage?: string | null;
  errorCode?: string | null;
  errorMessage?: string | null;
  attemptCount: number;
  video?: GeneratedVideo | null;
  createdAt: string;
  updatedAt: string;
  completedAt?: string | null;
}

export interface ProjectDetail {
  project: Project;
  jobs: GenerationJob[];
  videos: GeneratedVideo[];
}

export interface UploadedAsset {
  id: string;
  originalFilename: string;
  mimeType: string;
  fileSizeBytes: number;
  previewUrl: string;
  retentionExpiresAt?: string;
  createdAt: string;
}

export interface ProviderCapabilities {
  id: string;
  displayName: string;
  configured: boolean;
  healthy: boolean;
  demoOnly: boolean;
  supportsTextToVideo: boolean;
  supportsImageToVideo: boolean;
  supportedStyles: string[];
  supportedAspectRatios: string[];
  supportedDurations: number[];
  supportedQualities: string[];
  supportedMotions: string[];
  statusMessage: string;
}

export interface ProvidersOverview {
  externalProviderConfigured: boolean;
  demoModeAvailable: boolean;
  activeProviderId?: string | null;
  configurationGuidance: string;
  providers: ProviderCapabilities[];
}

export interface UsageRecord {
  id: string;
  usageType: string;
  units: number;
  bytesDelta: number;
  usageDate: string;
  createdAt: string;
}

export interface AdminAnalytics {
  totalUsers: number;
  activeUsersLast7Days: number;
  totalProjects: number;
  totalJobs: number;
  completedJobs: number;
  failedJobs: number;
  activeQueuedOrProcessingJobs: number;
  totalStorageBytesUsed: number;
  ffmpegHealthy: boolean;
  providerHealth: ProviderCapabilities[];
}

export interface AdminSetting {
  settingKey: string;
  settingValue: string;
  description?: string;
  updatedAt: string;
}

export interface UserQuotaRecord {
  userId: string;
  dailyT2vLimit: number;
  dailyI2vLimit: number;
  maxConcurrentJobs: number;
  maxStorageBytes: number;
  usedStorageBytes: number;
}
