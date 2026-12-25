package ai.vidora.service.media;

import ai.vidora.config.VidoraProperties;
import ai.vidora.exception.ApiException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Java orchestration service for FFmpeg media tasks.
 * Supports delegating to an isolated FFmpeg worker container (VIDORA_FFMPEG_MODE=worker)
 * or executing local FFmpeg via ProcessBuilder with strict argument allowlists and timeouts (never via shell).
 */
@Slf4j
@Service
public class FfmpegMediaProcessingService implements MediaProcessingService {

    private final VidoraProperties properties;
    private final ObjectMapper objectMapper;

    public FfmpegMediaProcessingService(VidoraProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean isHealthy() {
        if (isWorkerMode()) {
            try {
                String res = workerClient().get()
                        .uri("/internal/health")
                        .header("X-Worker-Secret", properties.getFfmpeg().getWorkerSharedSecret())
                        .retrieve()
                        .bodyToMono(String.class)
                        .block();
                return res != null && res.contains("UP");
            } catch (Exception ex) {
                log.debug("Worker health check failed: {}", ex.getMessage());
                return false;
            }
        }
        try {
            Process p = new ProcessBuilder(properties.getFfmpeg().getBinary(), "-version")
                    .redirectErrorStream(true)
                    .start();
            boolean finished = p.waitFor(5, TimeUnit.SECONDS);
            if (!finished) {
                p.destroyForcibly();
                return false;
            }
            return p.exitValue() == 0;
        } catch (Exception ex) {
            return false;
        }
    }

    @Override
    public VideoMetadata probeMetadata(Path videoFile) {
        if (isWorkerMode()) {
            return remoteProbe(videoFile);
        }
        List<String> cmd = List.of(
                properties.getFfmpeg().getProbeBinary(),
                "-v", "quiet",
                "-print_format", "json",
                "-show_format",
                "-show_streams",
                videoFile.toAbsolutePath().toString()
        );
        String json = runProcess(cmd, 30);
        try {
            JsonNode root = objectMapper.readTree(json);
            JsonNode streams = root.path("streams");
            int width = 0;
            int height = 0;
            boolean hasAudio = false;
            boolean hasVideo = false;
            for (JsonNode s : streams) {
                String codecType = s.path("codec_type").asText();
                if ("video".equals(codecType)) {
                    hasVideo = true;
                    width = s.path("width").asInt(0);
                    height = s.path("height").asInt(0);
                } else if ("audio".equals(codecType)) {
                    hasAudio = true;
                }
            }
            double duration = root.path("format").path("duration").asDouble(0.0);
            long size = Files.size(videoFile);
            if (!hasVideo || width <= 0 || height <= 0 || duration <= 0) {
                throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_VIDEO_OUTPUT", "Generated file failed video stream validation.");
            }
            return new VideoMetadata(true, duration, width, height, hasAudio, size);
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "FFPROBE_FAILED", "Failed to inspect video metadata: " + ex.getMessage());
        }
    }

    @Override
    public void normalizeAndTranscode(
            Path inputVideo,
            Path outputMp4,
            String aspectRatio,
            String quality,
            Path optionalAudioFile
    ) {
        if (isWorkerMode()) {
            remoteTranscode(inputVideo, outputMp4, aspectRatio, quality, optionalAudioFile);
            return;
        }
        int[] dims = resolveDimensions(aspectRatio, quality);
        String vf = String.format(
                "scale=%d:%d:force_original_aspect_ratio=decrease,pad=%d:%d:(ow-iw)/2:(oh-ih)/2:color=#09090F,setsar=1",
                dims[0], dims[1], dims[0], dims[1]
        );

        List<String> cmd = new ArrayList<>();
        cmd.add(properties.getFfmpeg().getBinary());
        cmd.add("-y");
        cmd.add("-i");
        cmd.add(inputVideo.toAbsolutePath().toString());
        if (optionalAudioFile != null) {
            cmd.add("-i");
            cmd.add(optionalAudioFile.toAbsolutePath().toString());
        }
        cmd.addAll(List.of(
                "-vf", vf,
                "-c:v", "libx264",
                "-preset", "fast",
                "-pix_fmt", "yuv420p",
                "-movflags", "+faststart",
                "-fs", (properties.getFfmpeg().getMaxOutputSizeMb() * 1024L * 1024L) + ""
        ));
        if (optionalAudioFile != null) {
            cmd.addAll(List.of("-c:a", "aac", "-shortest"));
        }
        cmd.add(outputMp4.toAbsolutePath().toString());

        runProcess(cmd, properties.getFfmpeg().getTimeoutSeconds());
    }

    @Override
    public void mergeVideos(List<Path> inputs, Path outputMp4, boolean fadeTransition) {
        if (inputs == null || inputs.isEmpty()) {
            throw ApiException.badRequest("NO_VIDEO_INPUTS", "At least one video is required for merging.");
        }
        if (isWorkerMode()) {
            remoteMerge(inputs, outputMp4, fadeTransition);
            return;
        }
        Path tempList = null;
        try {
            tempList = Files.createTempFile("vidora-concat-", ".txt");
            StringBuilder sb = new StringBuilder();
            for (Path p : inputs) {
                sb.append("file '").append(p.toAbsolutePath().toString().replace("'", "'\\''")).append("'\n");
            }
            Files.writeString(tempList, sb.toString(), StandardCharsets.UTF_8);

            List<String> cmd = new ArrayList<>(List.of(
                    properties.getFfmpeg().getBinary(),
                    "-y",
                    "-f", "concat",
                    "-safe", "0",
                    "-i", tempList.toAbsolutePath().toString()
            ));
            if (fadeTransition) {
                cmd.addAll(List.of("-vf", "fade=t=in:st=0:d=0.5"));
            }
            cmd.addAll(List.of("-c:v", "libx264", "-pix_fmt", "yuv420p", "-movflags", "+faststart", outputMp4.toAbsolutePath().toString()));
            runProcess(cmd, properties.getFfmpeg().getTimeoutSeconds());
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "MERGE_FAILED", "Failed to prepare concat manifest.");
        } finally {
            if (tempList != null) {
                try { Files.deleteIfExists(tempList); } catch (IOException ignored) {}
            }
        }
    }

    @Override
    public void extractThumbnail(Path videoFile, Path outputJpg) {
        if (isWorkerMode()) {
            remoteThumbnail(videoFile, outputJpg);
            return;
        }
        List<String> cmd = List.of(
                properties.getFfmpeg().getBinary(),
                "-y",
                "-ss", "00:00:01",
                "-i", videoFile.toAbsolutePath().toString(),
                "-vframes", "1",
                "-q:v", "3",
                outputJpg.toAbsolutePath().toString()
        );
        runProcess(cmd, 30);
    }

    @Override
    public void renderDemoSampleVideo(
            String aspectRatio,
            String quality,
            int durationSeconds,
            byte[] sourceImageBytes,
            Path outputMp4
    ) {
        if (isWorkerMode()) {
            remoteDemoSample(aspectRatio, quality, durationSeconds, sourceImageBytes, outputMp4);
            return;
        }
        int[] dims = resolveDimensions(aspectRatio, quality);
        Path tempImg = null;
        try {
            List<String> cmd = new ArrayList<>();
            cmd.add(properties.getFfmpeg().getBinary());
            cmd.add("-y");
            if (sourceImageBytes != null && sourceImageBytes.length > 0) {
                tempImg = Files.createTempFile("vidora-demo-src-", ".png");
                Files.write(tempImg, sourceImageBytes);
                cmd.addAll(List.of(
                        "-loop", "1",
                        "-t", String.valueOf(durationSeconds),
                        "-i", tempImg.toAbsolutePath().toString(),
                        "-vf", String.format("scale=%d:%d:force_original_aspect_ratio=decrease,pad=%d:%d:(ow-iw)/2:(oh-ih)/2:color=#09090F,zoompan=z='min(zoom+0.0015,1.12)':d=%d:s=%dx%d",
                                dims[0], dims[1], dims[0], dims[1], durationSeconds * 24, dims[0], dims[1])
                ));
            } else {
                cmd.addAll(List.of(
                        "-f", "lavfi",
                        "-i", String.format("testsrc2=size=%dx%d:rate=24:duration=%d", dims[0], dims[1], durationSeconds)
                ));
            }
            cmd.addAll(List.of(
                    "-c:v", "libx264",
                    "-pix_fmt", "yuv420p",
                    "-movflags", "+faststart",
                    outputMp4.toAbsolutePath().toString()
            ));
            runProcess(cmd, properties.getFfmpeg().getTimeoutSeconds());
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "DEMO_RENDER_FAILED", "Failed to prepare demo source asset.");
        } finally {
            if (tempImg != null) {
                try { Files.deleteIfExists(tempImg); } catch (IOException ignored) {}
            }
        }
    }

    private boolean isWorkerMode() {
        return "worker".equalsIgnoreCase(properties.getFfmpeg().getMode());
    }

    private WebClient workerClient() {
        return WebClient.builder()
                .baseUrl(properties.getFfmpeg().getWorkerUrl())
                .codecs(c -> c.defaultCodecs().maxInMemorySize(260 * 1024 * 1024))
                .build();
    }

    private VideoMetadata remoteProbe(Path videoFile) {
        MultipartBodyBuilder mb = new MultipartBodyBuilder();
        mb.part("file", new FileSystemResource(videoFile));
        return workerClient().post()
                .uri("/internal/probe")
                .header("X-Worker-Secret", properties.getFfmpeg().getWorkerSharedSecret())
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(BodyInserters.fromMultipartData(mb.build()))
                .retrieve()
                .bodyToMono(VideoMetadata.class)
                .block();
    }

    private void remoteTranscode(Path inputVideo, Path outputMp4, String aspectRatio, String quality, Path optionalAudio) {
        MultipartBodyBuilder mb = new MultipartBodyBuilder();
        mb.part("file", new FileSystemResource(inputVideo));
        mb.part("aspectRatio", aspectRatio);
        mb.part("quality", quality);
        if (optionalAudio != null) {
            mb.part("audio", new FileSystemResource(optionalAudio));
        }
        byte[] out = workerClient().post()
                .uri("/internal/transcode")
                .header("X-Worker-Secret", properties.getFfmpeg().getWorkerSharedSecret())
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(BodyInserters.fromMultipartData(mb.build()))
                .retrieve()
                .bodyToMono(byte[].class)
                .block();
        writeOutput(out, outputMp4);
    }

    private void remoteMerge(List<Path> inputs, Path outputMp4, boolean fadeTransition) {
        MultipartBodyBuilder mb = new MultipartBodyBuilder();
        for (Path p : inputs) {
            mb.part("files", new FileSystemResource(p));
        }
        mb.part("fadeTransition", String.valueOf(fadeTransition));
        byte[] out = workerClient().post()
                .uri("/internal/merge")
                .header("X-Worker-Secret", properties.getFfmpeg().getWorkerSharedSecret())
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(BodyInserters.fromMultipartData(mb.build()))
                .retrieve()
                .bodyToMono(byte[].class)
                .block();
        writeOutput(out, outputMp4);
    }

    private void remoteThumbnail(Path videoFile, Path outputJpg) {
        MultipartBodyBuilder mb = new MultipartBodyBuilder();
        mb.part("file", new FileSystemResource(videoFile));
        byte[] out = workerClient().post()
                .uri("/internal/thumbnail")
                .header("X-Worker-Secret", properties.getFfmpeg().getWorkerSharedSecret())
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(BodyInserters.fromMultipartData(mb.build()))
                .retrieve()
                .bodyToMono(byte[].class)
                .block();
        writeOutput(out, outputJpg);
    }

    private void remoteDemoSample(String aspectRatio, String quality, int durationSeconds, byte[] sourceImageBytes, Path outputMp4) {
        MultipartBodyBuilder mb = new MultipartBodyBuilder();
        mb.part("aspectRatio", aspectRatio);
        mb.part("quality", quality);
        mb.part("durationSeconds", String.valueOf(durationSeconds));
        if (sourceImageBytes != null && sourceImageBytes.length > 0) {
            mb.part("image", sourceImageBytes).filename("source.png");
        }
        byte[] out = workerClient().post()
                .uri("/internal/demo-sample")
                .header("X-Worker-Secret", properties.getFfmpeg().getWorkerSharedSecret())
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(BodyInserters.fromMultipartData(mb.build()))
                .retrieve()
                .bodyToMono(byte[].class)
                .block();
        writeOutput(out, outputMp4);
    }

    private void writeOutput(byte[] out, Path destination) {
        if (out == null || out.length == 0) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "FFMPEG_WORKER_EMPTY", "FFmpeg worker returned an empty response.");
        }
        try {
            Files.createDirectories(destination.getParent());
            Files.write(destination, out);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "LOCAL_IO_ERROR", "Failed to write FFmpeg worker output.");
        }
    }

    private String runProcess(List<String> command, int timeoutSeconds) {
        try {
            ProcessBuilder pb = new ProcessBuilder(command);
            pb.redirectErrorStream(true);
            Process process = pb.start();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new ApiException(HttpStatus.GATEWAY_TIMEOUT, "FFMPEG_TIMEOUT", "Video processing timed out.");
            }
            if (process.exitValue() != 0) {
                log.error("FFmpeg exited with code {}: {}", process.exitValue(), output);
                throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "FFMPEG_FAILED", "FFmpeg processing failed.");
            }
            return output;
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "FFMPEG_UNAVAILABLE", "FFmpeg execution failed: " + ex.getMessage());
        }
    }

    public static int[] resolveDimensions(String aspectRatio, String quality) {
        int shortEdge = switch (quality == null ? "720p" : quality) {
            case "480p" -> 480;
            case "1080p" -> 1080;
            default -> 720;
        };
        return switch (aspectRatio == null ? "16:9" : aspectRatio) {
            case "9:16" -> new int[]{shortEdge, even((int) Math.round(shortEdge * 16.0 / 9.0))};
            case "1:1" -> new int[]{shortEdge, shortEdge};
            default -> new int[]{even((int) Math.round(shortEdge * 16.0 / 9.0)), shortEdge};
        };
    }

    private static int even(int n) {
        return (n % 2 == 0) ? n : n + 1;
    }
}
