package ai.vidora.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@Getter
@Setter
@ConfigurationProperties(prefix = "vidora")
public class VidoraProperties {

    private Cors cors = new Cors();
    private Supabase supabase = new Supabase();
    private Ai ai = new Ai();
    private Ffmpeg ffmpeg = new Ffmpeg();
    private Queue queue = new Queue();
    private Storage storage = new Storage();
    private RateLimit rateLimit = new RateLimit();

    @Getter
    @Setter
    public static class Cors {
        private List<String> allowedOrigins = List.of("http://localhost:5173");
    }

    @Getter
    @Setter
    public static class Supabase {
        private String url = "";
        private String jwtSecret = "";
        private String serviceRoleKey = "";
        private String storageBucket = "vidora-assets";
        private int signedUrlTtlSeconds = 900;
    }

    @Getter
    @Setter
    public static class Ai {
        private String activeProvider = "none";
        private boolean demoModeEnabled = false;
        private Replicate replicate = new Replicate();
        private Runway runway = new Runway();
        private Fal fal = new Fal();
        private HuggingFace huggingface = new HuggingFace();
        private OpenSource opensource = new OpenSource();

        @Getter @Setter
        public static class Replicate {
            private String apiToken = "";
            private String t2vModel = "wavespeedai/wan-2.1-t2v-480p";
            private String i2vModel = "wavespeedai/wan-2.1-i2v-480p";
        }

        @Getter @Setter
        public static class Runway {
            private String apiKey = "";
            private String baseUrl = "https://api.dev.runwayml.com/v1";
        }

        @Getter @Setter
        public static class Fal {
            private String apiKey = "";
            private String t2vEndpoint = "fal-ai/wan/v2.1/text-to-video";
            private String i2vEndpoint = "fal-ai/wan/v2.1/image-to-video";
        }

        @Getter @Setter
        public static class HuggingFace {
            private String apiToken = "";
            private String t2vEndpoint = "fal-ai/fal-ai/wan-t2v";
            private String i2vEndpoint = "fal-ai/fal-ai/wan-i2v";
        }

        @Getter @Setter
        public static class OpenSource {
            private String endpoint = "";
            private String apiKey = "";
        }
    }

    @Getter
    @Setter
    public static class Ffmpeg {
        private String mode = "local";
        private String workerUrl = "http://localhost:8081";
        private String workerSharedSecret = "";
        private String binary = "ffmpeg";
        private String probeBinary = "ffprobe";
        private int timeoutSeconds = 120;
        private int maxOutputSizeMb = 250;
    }

    @Getter
    @Setter
    public static class Queue {
        private long pollIntervalMs = 1500;
        private int jobTimeoutSeconds = 600;
        private int maxAttempts = 3;
        private String workerId = "vidora-backend-1";
    }

    @Getter
    @Setter
    public static class Storage {
        private String localDevDir = "./storage-dev";
        private int assetRetentionDays = 14;
    }

    @Getter
    @Setter
    public static class RateLimit {
        private int requestsPerMinute = 90;
        private int generationRequestsPerMinute = 12;
    }
}
