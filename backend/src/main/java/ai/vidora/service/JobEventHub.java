package ai.vidora.service;

import ai.vidora.dto.ApiDtos;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Slf4j
@Service
public class JobEventHub {

    private final Map<UUID, List<SseEmitter>> emitters = new ConcurrentHashMap<>();

    public SseEmitter subscribe(UUID jobId, ApiDtos.GenerationJobDto initialSnapshot) {
        SseEmitter emitter = new SseEmitter(10 * 60 * 1000L);
        emitters.computeIfAbsent(jobId, k -> new CopyOnWriteArrayList<>()).add(emitter);

        Runnable remove = () -> removeEmitter(jobId, emitter);
        emitter.onCompletion(remove);
        emitter.onTimeout(remove);
        emitter.onError(e -> remove.run());

        try {
            emitter.send(SseEmitter.event().name("job-update").data(initialSnapshot));
        } catch (IOException ex) {
            remove.run();
        }
        return emitter;
    }

    public void publish(ApiDtos.GenerationJobDto snapshot) {
        UUID jobId = UUID.fromString(snapshot.id());
        List<SseEmitter> list = emitters.get(jobId);
        if (list == null || list.isEmpty()) {
            return;
        }
        for (SseEmitter emitter : list) {
            try {
                emitter.send(SseEmitter.event().name("job-update").data(snapshot));
                if ("COMPLETED".equals(snapshot.status())
                        || "FAILED".equals(snapshot.status())
                        || "CANCELLED".equals(snapshot.status())) {
                    emitter.complete();
                    removeEmitter(jobId, emitter);
                }
            } catch (IOException ex) {
                removeEmitter(jobId, emitter);
            }
        }
    }

    private void removeEmitter(UUID jobId, SseEmitter emitter) {
        List<SseEmitter> list = emitters.get(jobId);
        if (list != null) {
            list.remove(emitter);
            if (list.isEmpty()) {
                emitters.remove(jobId);
            }
        }
    }
}
