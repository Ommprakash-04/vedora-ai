package ai.vidora.domain;

public final class Enums {
    private Enums() {}

    public enum UserRole { USER, ADMIN }
    public enum UserStatus { ACTIVE, SUSPENDED }
    public enum ProjectType { TEXT_TO_VIDEO, IMAGE_TO_VIDEO, COMPOSITE }
    public enum ProjectStatus { DRAFT, QUEUED, PROCESSING, RENDERING, COMPLETED, FAILED, CANCELLED }
    public enum JobType { TEXT_TO_VIDEO, IMAGE_TO_VIDEO }
    public enum JobStatus { QUEUED, PROCESSING, RENDERING, COMPLETED, FAILED, CANCELLED }
    public enum UsageType { TEXT_TO_VIDEO, IMAGE_TO_VIDEO, STORAGE_UPLOAD, STORAGE_DELETE, FFMPEG_PROCESS }
}
