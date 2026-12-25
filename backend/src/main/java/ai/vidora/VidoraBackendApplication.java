package ai.vidora;

import ai.vidora.config.VidoraProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties(VidoraProperties.class)
public class VidoraBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(VidoraBackendApplication.class, args);
    }
}
