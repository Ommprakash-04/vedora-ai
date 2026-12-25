package ai.vidora.worker;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class WorkerControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void rejectsMissingOrInvalidWorkerSecret() throws Exception {
        mockMvc.perform(get("/internal/health"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/internal/health").header("X-Worker-Secret", "wrong"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/internal/health").header("X-Worker-Secret", "dev-worker-secret"))
                .andExpect(status().isOk());
    }
}
