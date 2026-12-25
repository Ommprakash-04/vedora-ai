package ai.vidora.worker;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/internal")
public class WorkerMediaController {

    public record ProbeResponse(boolean valid, double durationSeconds, int width, int height, boolean hasAudio, long fileSizeBytes) {}

    private final ObjectMapper objectMapper;

    @Value("${vidora.worker.shared-secret}")
    private String sharedSecret;

    @Value("${vidora.worker.ffmpeg-binary:ffmpeg}")
    private String ffmpegBinary;

    @Value("${vidora.worker.ffprobe-binary:ffprobe}")
    private String ffprobeBinary;

    @Value("${vidora.worker.timeout-seconds:120}")
    private int timeoutSeconds;

    @Value("${vidora.worker.max-output-size-mb:250}")
    private int maxOutputSizeMb;

    @Value("${vidora.worker.temp-dir:./tmp/vidora-worker}")
    private String tempDir;

    public WorkerMediaController(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @GetMapping("/health")
    public Map<String, Object> health(@RequestHeader(value = "X-Worker-Secret", required = false) String secret) {
        verifySecret(secret);
        boolean ok = checkBinary(ffmpegBinary);
        return Map.of("status", ok ? "UP" : "DOWN", "ffmpegAvailable", ok);
    }

    @PostMapping("/probe")
    public ProbeResponse probe(
            @RequestHeader(value = "X-Worker-Secret", required = false) String secret,
            @RequestParam("file") MultipartFile file
    ) throws IOException {
        verifySecret(secret);
        Path work = createJobDir();
        try {
            Path in = work.resolve("input.mp4");
            file.transferTo(in);
            String json = runProcess(List.of(
                    ffprobeBinary, "-v", "quiet", "-print_format", "json", "-show_format", "-show_streams", in.toString()
            ), 30);
            JsonNode root = objectMapper.readTree(json);
            int width = 0, height = 0;
            boolean hasAudio = false, hasVideo = false;
            for (JsonNode s : root.path("streams")) {
                String type = s.path("codec_type").asText();
                if ("video".equals(type)) {
                    hasVideo = true;
                    width = s.path("width").asInt();
                    height = s.path("height").asInt();
                } else if ("audio".equals(type)) {
                    hasAudio = true;
                }
            }
            double duration = root.path("format").path("duration").asDouble(0.0);
            if (!hasVideo || width <= 0 || height <= 0 || duration <= 0) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Invalid video stream");
            }
            return new ProbeResponse(true, duration, width, height, hasAudio, Files.size(in));
        } finally {
            cleanupDir(work);
        }
    }

    @PostMapping(value = "/transcode", produces = "video/mp4")
    public ResponseEntity<byte[]> transcode(
            @RequestHeader(value = "X-Worker-Secret", required = false) String secret,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "aspectRatio", defaultValue = "16:9") String aspectRatio,
            @RequestParam(value = "quality", defaultValue = "720p") String quality,
            @RequestParam(value = "audio", required = false) MultipartFile audio
    ) throws IOException {
        verifySecret(secret);
        Path work = createJobDir();
        try {
            Path in = work.resolve("input.mp4");
            Path out = work.resolve("output.mp4");
            file.transferTo(in);

            Path audioPath = null;
            if (audio != null && !audio.isEmpty()) {
                audioPath = work.resolve("audio.aac");
                audio.transferTo(audioPath);
            }

            int[] dims = resolveDimensions(aspectRatio, quality);
            String vf = String.format(
                    "scale=%d:%d:force_original_aspect_ratio=decrease,pad=%d:%d:(ow-iw)/2:(oh-ih)/2:color=#09090F,setsar=1",
                    dims[0], dims[1], dims[0], dims[1]
            );

            List<String> cmd = new ArrayList<>();
            cmd.add(ffmpegBinary);
            cmd.add("-y");
            cmd.addAll(List.of("-i", in.toString()));
            if (audioPath != null) {
                cmd.addAll(List.of("-i", audioPath.toString()));
            }
            cmd.addAll(List.of(
                    "-vf", vf,
                    "-c:v", "libx264", "-preset", "fast", "-pix_fmt", "yuv420p", "-movflags", "+faststart",
                    "-fs", String.valueOf(maxOutputSizeMb * 1024L * 1024L)
            ));
            if (audioPath != null) {
                cmd.addAll(List.of("-c:a", "aac", "-shortest"));
            }
            cmd.add(out.toString());

            runProcess(cmd, timeoutSeconds);
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType("video/mp4"))
                    .body(Files.readAllBytes(out));
        } finally {
            cleanupDir(work);
        }
    }

    @PostMapping(value = "/merge", produces = "video/mp4")
    public ResponseEntity<byte[]> merge(
            @RequestHeader(value = "X-Worker-Secret", required = false) String secret,
            @RequestParam("files") List<MultipartFile> files,
            @RequestParam(value = "fadeTransition", defaultValue = "false") boolean fadeTransition
    ) throws IOException {
        verifySecret(secret);
        if (files == null || files.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No input files");
        }
        Path work = createJobDir();
        try {
            StringBuilder listContent = new StringBuilder();
            int idx = 0;
            for (MultipartFile mf : files) {
                Path p = work.resolve("part-" + (idx++) + ".mp4");
                mf.transferTo(p);
                listContent.append("file '").append(p.toAbsolutePath().toString().replace("'", "'\\''")).append("'\n");
            }
            Path listFile = work.resolve("concat.txt");
            Files.writeString(listFile, listContent.toString(), StandardCharsets.UTF_8);
            Path out = work.resolve("merged.mp4");

            List<String> cmd = new ArrayList<>(List.of(
                    ffmpegBinary, "-y", "-f", "concat", "-safe", "0", "-i", listFile.toString()
            ));
            if (fadeTransition) {
                cmd.addAll(List.of("-vf", "fade=t=in:st=0:d=0.5"));
            }
            cmd.addAll(List.of("-c:v", "libx264", "-pix_fmt", "yuv420p", "-movflags", "+faststart", out.toString()));
            runProcess(cmd, timeoutSeconds);
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType("video/mp4"))
                    .body(Files.readAllBytes(out));
        } finally {
            cleanupDir(work);
        }
    }

    @PostMapping(value = "/thumbnail", produces = MediaType.IMAGE_JPEG_VALUE)
    public ResponseEntity<byte[]> thumbnail(
            @RequestHeader(value = "X-Worker-Secret", required = false) String secret,
            @RequestParam("file") MultipartFile file
    ) throws IOException {
        verifySecret(secret);
        Path work = createJobDir();
        try {
            Path in = work.resolve("input.mp4");
            Path out = work.resolve("thumb.jpg");
            file.transferTo(in);
            runProcess(List.of(
                    ffmpegBinary, "-y", "-ss", "00:00:01", "-i", in.toString(), "-vframes", "1", "-q:v", "3", out.toString()
            ), 30);
            return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).body(Files.readAllBytes(out));
        } finally {
            cleanupDir(work);
        }
    }

    @PostMapping(value = "/demo-sample", produces = "video/mp4")
    public ResponseEntity<byte[]> demoSample(
            @RequestHeader(value = "X-Worker-Secret", required = false) String secret,
            @RequestParam(value = "aspectRatio", defaultValue = "16:9") String aspectRatio,
            @RequestParam(value = "quality", defaultValue = "720p") String quality,
            @RequestParam(value = "durationSeconds", defaultValue = "5") int durationSeconds,
            @RequestParam(value = "image", required = false) MultipartFile image
    ) throws IOException {
        verifySecret(secret);
        int boundedDuration = Math.max(2, Math.min(10, durationSeconds));
        int[] dims = resolveDimensions(aspectRatio, quality);
        Path work = createJobDir();
        try {
            Path out = work.resolve("demo.mp4");
            List<String> cmd = new ArrayList<>();
            cmd.add(ffmpegBinary);
            cmd.add("-y");
            if (image != null && !image.isEmpty()) {
                Path img = work.resolve("src.png");
                image.transferTo(img);
                cmd.addAll(List.of(
                        "-loop", "1", "-t", String.valueOf(boundedDuration), "-i", img.toString(),
                        "-vf", String.format("scale=%d:%d:force_original_aspect_ratio=decrease,pad=%d:%d:(ow-iw)/2:(oh-ih)/2:color=#09090F",
                                dims[0], dims[1], dims[0], dims[1])
                ));
            } else {
                cmd.addAll(List.of(
                        "-f", "lavfi",
                        "-i", String.format("testsrc2=size=%dx%d:rate=24:duration=%d", dims[0], dims[1], boundedDuration)
                ));
            }
            cmd.addAll(List.of("-c:v", "libx264", "-pix_fmt", "yuv420p", "-movflags", "+faststart", out.toString()));
            runProcess(cmd, timeoutSeconds);
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType("video/mp4"))
                    .body(Files.readAllBytes(out));
        } finally {
            cleanupDir(work);
        }
    }

    private void verifySecret(String secret) {
        if (sharedSecret != null && !sharedSecret.isBlank() && !sharedSecret.equals(secret)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid worker secret");
        }
    }

    private boolean checkBinary(String binary) {
        try {
            Process p = new ProcessBuilder(binary, "-version").redirectErrorStream(true).start();
            boolean done = p.waitFor(5, TimeUnit.SECONDS);
            if (!done) {
                p.destroyForcibly();
                return false;
            }
            return p.exitValue() == 0;
        } catch (Exception ex) {
            return false;
        }
    }

    private String runProcess(List<String> cmd, int timeoutSec) {
        try {
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            boolean done = p.waitFor(timeoutSec, TimeUnit.SECONDS);
            if (!done) {
                p.destroyForcibly();
                throw new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT, "FFmpeg timed out");
            }
            if (p.exitValue() != 0) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "FFmpeg failed: " + output);
            }
            return output;
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "FFmpeg error: " + ex.getMessage());
        }
    }

    private Path createJobDir() throws IOException {
        Path base = Paths.get(tempDir).toAbsolutePath().normalize();
        Path dir = base.resolve(UUID.randomUUID().toString());
        Files.createDirectories(dir);
        return dir;
    }

    private void cleanupDir(Path dir) {
        try {
            if (Files.exists(dir)) {
                try (var walk = Files.walk(dir)) {
                    walk.sorted((a, b) -> b.compareTo(a)).forEach(p -> {
                        try { Files.deleteIfExists(p); } catch (IOException ignored) {}
                    });
                }
            }
        } catch (IOException ignored) {}
    }

    private int[] resolveDimensions(String aspectRatio, String quality) {
        int shortEdge = switch (quality) {
            case "480p" -> 480;
            case "1080p" -> 1080;
            default -> 720;
        };
        return switch (aspectRatio) {
            case "9:16" -> new int[]{shortEdge, even((int) Math.round(shortEdge * 16.0 / 9.0))};
            case "1:1" -> new int[]{shortEdge, shortEdge};
            default -> new int[]{even((int) Math.round(shortEdge * 16.0 / 9.0)), shortEdge};
        };
    }

    private int even(int n) {
        return (n % 2 == 0) ? n : n + 1;
    }
}
