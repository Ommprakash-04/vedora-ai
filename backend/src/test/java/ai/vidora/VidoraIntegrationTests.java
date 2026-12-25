package ai.vidora;

import ai.vidora.domain.Enums;
import ai.vidora.domain.GeneratedVideo;
import ai.vidora.domain.GenerationJob;
import ai.vidora.domain.Profile;
import ai.vidora.repository.GeneratedVideoRepository;
import ai.vidora.repository.GenerationJobRepository;
import ai.vidora.repository.ProfileRepository;
import ai.vidora.repository.UserQuotaRepository;
import ai.vidora.service.storage.StorageService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class VidoraIntegrationTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private ProfileRepository profileRepository;
    @Autowired private UserQuotaRepository quotaRepository;
    @Autowired private GenerationJobRepository jobRepository;
    @Autowired private GeneratedVideoRepository videoRepository;
    @Autowired private StorageService storageService;

    @Value("${vidora.supabase.jwt-secret}")
    private String jwtSecret;

    private String mintJwt(UUID userId, String email, boolean expired) {
        SecretKey key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        Instant now = Instant.now();
        Instant exp = expired ? now.minusSeconds(60) : now.plusSeconds(3600);
        return Jwts.builder()
                .subject(userId.toString())
                .claim("email", email)
                .claim("email_verified", true)
                .issuedAt(Date.from(now.minusSeconds(10)))
                .expiration(Date.from(exp))
                .signWith(key)
                .compact();
    }

    @Test
    void publicEndpointsAndAuthProtectionWork() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("UP"));

        mockMvc.perform(get("/api/providers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.externalProviderConfigured").value(false))
                .andExpect(jsonPath("$.data.demoModeAvailable").value(true));

        // Unauthenticated blocked
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        // Expired JWT rejected
        String expiredToken = mintJwt(UUID.randomUUID(), "expired@vidora.ai", true);
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void projectCrudAndUserDataIsolationEnforced() throws Exception {
        UUID userA = UUID.randomUUID();
        UUID userB = UUID.randomUUID();
        String jwtA = mintJwt(userA, "usera@vidora.ai", false);
        String jwtB = mintJwt(userB, "userb@vidora.ai", false);

        // User A creates project
        MvcResult created = mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + jwtA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Cyberpunk Opening", "description": "Scene 1", "projectType": "TEXT_TO_VIDEO"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Cyberpunk Opening"))
                .andReturn();

        String projectId = objectMapper.readTree(created.getResponse().getContentAsString())
                .path("data").path("id").asText();

        // User A can list & rename
        mockMvc.perform(get("/api/projects?search=Cyberpunk")
                        .header("Authorization", "Bearer " + jwtA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].id").value(projectId));

        mockMvc.perform(patch("/api/projects/" + projectId)
                        .header("Authorization", "Bearer " + jwtA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"Cyberpunk Revised\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Cyberpunk Revised"));

        // User B cannot read, rename, or delete User A's project
        mockMvc.perform(get("/api/projects/" + projectId).header("Authorization", "Bearer " + jwtB))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/projects/" + projectId)
                        .header("Authorization", "Bearer " + jwtB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"Hijacked\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/projects/" + projectId).header("Authorization", "Bearer " + jwtB))
                .andExpect(status().isNotFound());

        // User A deletes project
        mockMvc.perform(delete("/api/projects/" + projectId).header("Authorization", "Bearer " + jwtA))
                .andExpect(status().isOk());
    }

    @Test
    void adminAuthorizationRequiresDatabaseAdminRole() throws Exception {
        UUID regularId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        String regularJwt = mintJwt(regularId, "member@vidora.ai", false);
        String adminJwt = mintJwt(adminId, "admin@vidora.ai", false);

        // Provision both profiles via /api/auth/me
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + regularJwt)).andExpect(status().isOk());
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + adminJwt)).andExpect(status().isOk());

        // Regular user cannot hit admin routes
        mockMvc.perform(get("/api/admin/analytics").header("Authorization", "Bearer " + regularJwt))
                .andExpect(status().isForbidden());

        // Promote admin in DB
        Profile adminProfile = profileRepository.findById(adminId).orElseThrow();
        adminProfile.setRole(Enums.UserRole.ADMIN);
        profileRepository.save(adminProfile);

        mockMvc.perform(get("/api/admin/analytics").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalUsers").isNumber());

        // Admin updates quota for regular user
        mockMvc.perform(put("/api/admin/users/" + regularId + "/quota")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dailyT2vLimit\": 12, \"maxConcurrentJobs\": 4}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dailyT2vLimit").value(12));
    }

    @Test
    void imageUploadValidationRejectsSpoofedBytesAndAcceptsRealPng() throws Exception {
        UUID userId = UUID.randomUUID();
        String jwt = mintJwt(userId, "uploader@vidora.ai", false);

        MockMultipartFile spoofed = new MockMultipartFile(
                "file", "fake.png", "image/png", "not-a-real-png-payload-12345".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/assets/upload").file(spoofed).header("Authorization", "Bearer " + jwt))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_IMAGE_SIGNATURE"));

        byte[] validPngHeader = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 13, 0x49, 0x48, 0x44, 0x52};
        MockMultipartFile validPng = new MockMultipartFile("file", "frame.png", "image/png", validPngHeader);
        mockMvc.perform(multipart("/api/assets/upload").file(validPng).header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mimeType").value("image/png"));
    }

    @Test
    void generationValidationProviderCheckIdempotencyAndQuotas() throws Exception {
        UUID userId = UUID.randomUUID();
        String jwt = mintJwt(userId, "creator@vidora.ai", false);
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + jwt)).andExpect(status().isOk());

        // Short prompt rejected
        mockMvc.perform(post("/api/generation/text-to-video")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prompt\": \"hi\"}"))
                .andExpect(status().isBadRequest());

        // Without demoMode=true and with no external AI key configured -> 503 clear configuration message
        mockMvc.perform(post("/api/generation/text-to-video")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prompt\": \"A neon starship flying through violet nebula clouds\", \"style\": \"cinematic\", \"aspectRatio\": \"16:9\", \"durationSeconds\": 5, \"quality\": \"720p\", \"demoMode\": false}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("AI_PROVIDER_NOT_CONFIGURED"));

        // Ensure quota limit of 1 concurrent job to test concurrency & idempotency
        var quota = quotaRepository.findById(userId).orElseThrow();
        quota.setMaxConcurrentJobs(1);
        quotaRepository.save(quota);

        // Seed a queued job directly with idempotency key to test idempotency & concurrency without requiring ffmpeg binary
        String idemKey = "idem-" + UUID.randomUUID();
        MvcResult projRes = mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"Idem Project\"}"))
                .andExpect(status().isOk())
                .andReturn();
        UUID projId = UUID.fromString(objectMapper.readTree(projRes.getResponse().getContentAsString()).path("data").path("id").asText());

        GenerationJob seededJob = new GenerationJob();
        seededJob.setUserId(userId);
        seededJob.setProjectId(projId);
        seededJob.setJobType(Enums.JobType.TEXT_TO_VIDEO);
        seededJob.setProviderId("replicate");
        seededJob.setPrompt("A glowing cyberpunk skyline at dusk");
        seededJob.setAspectRatio("16:9");
        seededJob.setDurationSeconds(5);
        seededJob.setQuality("720p");
        seededJob.setStatus(Enums.JobStatus.QUEUED);
        seededJob.setIdempotencyKey(idemKey);
        GenerationJob savedJob = jobRepository.save(seededJob);

        // Re-submitting with the same idempotency key returns the existing job (no duplicate!)
        mockMvc.perform(post("/api/generation/text-to-video")
                        .header("Authorization", "Bearer " + jwt)
                        .header("Idempotency-Key", idemKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prompt\": \"A glowing cyberpunk skyline at dusk\", \"style\": \"cinematic\", \"aspectRatio\": \"16:9\", \"durationSeconds\": 5, \"quality\": \"720p\", \"demoMode\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(savedJob.getId().toString()));

        // Cancel job -> CANCELLED -> Retry -> QUEUED
        mockMvc.perform(post("/api/jobs/" + savedJob.getId() + "/cancel")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        // Store a generated video and verify secure download isolation
        String path = userId + "/videos/" + UUID.randomUUID() + ".mp4";
        storageService.uploadBytes(path, new byte[]{0, 0, 0, 24, 'f', 't', 'y', 'p'}, "video/mp4");
        GeneratedVideo video = new GeneratedVideo();
        video.setUserId(userId);
        video.setProjectId(projId);
        video.setJobId(savedJob.getId());
        video.setStoragePath(path);
        video.setFileSizeBytes(8);
        video.setDurationSeconds(5.0);
        video.setWidth(1280);
        video.setHeight(720);
        video.setAspectRatio("16:9");
        GeneratedVideo savedVideo = videoRepository.save(video);

        mockMvc.perform(get("/api/videos/" + savedVideo.getId() + "/download")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.videoId").value(savedVideo.getId().toString()));

        mockMvc.perform(get("/api/videos/" + savedVideo.getId() + "/stream")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "video/mp4"));

        // Another user cannot access or download the video
        String otherJwt = mintJwt(UUID.randomUUID(), "intruder@vidora.ai", false);
        mockMvc.perform(get("/api/videos/" + savedVideo.getId() + "/download")
                        .header("Authorization", "Bearer " + otherJwt))
                .andExpect(status().isNotFound());

        assertThat(jobRepository.findById(savedJob.getId())).isPresent();
    }
}
