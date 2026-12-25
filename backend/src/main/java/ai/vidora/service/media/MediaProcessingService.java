package ai.vidora.service.media;

import java.nio.file.Path;
import java.util.List;

public interface MediaProcessingService {

    record VideoMetadata(
            boolean valid,
            double durationSeconds,
            int width,
            int height,
            boolean hasAudio,
            long fileSizeBytes
    ) {}

    boolean isHealthy();

    VideoMetadata probeMetadata(Path videoFile);

    void normalizeAndTranscode(
            Path inputVideo,
            Path outputMp4,
            String aspectRatio,
            String quality,
            Path optionalAudioFile
    );

    void mergeVideos(List<Path> inputs, Path outputMp4, boolean fadeTransition);

    void extractThumbnail(Path videoFile, Path outputJpg);

    void renderDemoSampleVideo(
            String aspectRatio,
            String quality,
            int durationSeconds,
            byte[] sourceImageBytes,
            Path outputMp4
    );
}
