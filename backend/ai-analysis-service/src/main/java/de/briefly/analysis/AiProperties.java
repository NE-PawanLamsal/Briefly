package de.briefly.analysis;

import java.nio.file.Path;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Settings below briefly.ai in application.yml. Which analyzer runs is decided by briefly.ai.mode. */
@ConfigurationProperties("briefly.ai")
public record AiProperties(Path promptDir, Path samplesDir, Gemini gemini) {

    public record Gemini(String apiKey, String model, String fallbackModel, String baseUrl, Duration timeout) {
    }
}
