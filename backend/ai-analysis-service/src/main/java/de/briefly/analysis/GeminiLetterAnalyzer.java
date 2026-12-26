package de.briefly.analysis;

import com.google.genai.Client;
import com.google.genai.errors.ApiException;
import com.google.genai.errors.GenAiIOException;
import com.google.genai.types.Content;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.HttpOptions;
import com.google.genai.types.HttpRetryOptions;
import com.google.genai.types.Part;
import com.google.genai.types.Schema;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.file.Files;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Real mode: sends the letter to Gemini with the versioned prompt and response schema from docs/prompts.
 * Starts with the main model. After two busy answers in a row (HTTP 429 or 503) it uses the fallback model
 * until the service is restarted.
 */
@Component
@ConditionalOnProperty(name = "briefly.ai.mode", havingValue = "gemini")
public class GeminiLetterAnalyzer implements LetterAnalyzer {

    private static final Logger log = LoggerFactory.getLogger(GeminiLetterAnalyzer.class);

    private static final int BUSY_ANSWERS_BEFORE_SWITCH = 2;
    /** Two tries with the main model and one with the fallback model. */
    private static final int MAX_TRIES = BUSY_ANSWERS_BEFORE_SWITCH + 1;

    private final Client client;
    private final String fallbackModel;
    private final Duration timeout;
    private final GenerateContentConfig config;

    // Shared by all requests of this service run, so both are only changed in synchronized methods.
    private String currentModel;
    private int busyAnswersInARow;

    public GeminiLetterAnalyzer(AiProperties properties) throws IOException {
        AiProperties.Gemini gemini = properties.gemini();
        if (!StringUtils.hasText(gemini.apiKey()) || !StringUtils.hasText(gemini.model())
                || !StringUtils.hasText(gemini.fallbackModel())) {
            throw new IllegalStateException(
                    "AI_MODE=gemini needs GEMINI_API_KEY, GEMINI_MODEL and GEMINI_FALLBACK_MODEL in .env");
        }
        currentModel = gemini.model();
        fallbackModel = gemini.fallbackModel();
        timeout = gemini.timeout();
        config = GenerateContentConfig.builder()
                .systemInstruction(Content.fromParts(Part.fromText(
                        Files.readString(properties.promptDir().resolve("system-instruction.md")))))
                .responseMimeType("application/json")
                .responseSchema(Schema.fromJson(
                        Files.readString(properties.promptDir().resolve("response-schema.json"))))
                .build();
        client = Client.builder()
                .apiKey(gemini.apiKey())
                .httpOptions(HttpOptions.builder()
                        .baseUrl(gemini.baseUrl())
                        .apiVersion("v1beta") // as in docs/project-overview.md section 4; the SDK default is v1
                        // The SDK must not retry on its own: analyse() decides about every request.
                        .retryOptions(HttpRetryOptions.builder().attempts(1))
                        .build())
                .build();
        log.info("AI mode: gemini, model {}, fallback model {}, prompt {}", currentModel, fallbackModel,
                properties.promptDir().getFileName());
    }

    @Override
    public String analyse(String letterText) {
        long end = System.nanoTime() + timeout.toNanos(); // one time limit for all tries together
        for (int tryNumber = 1; ; tryNumber++) {
            String model = currentModel();
            try {
                String answer = send(model, letterText, Duration.ofNanos(end - System.nanoTime()));
                answered(model);
                return answer;
            } catch (ApiException e) {
                // Only code and status: the message could repeat parts of the request.
                log.warn("Gemini model {} returned HTTP {} {}", model, e.code(), e.status());
                boolean busy = e.code() == 429 || e.code() == 503;
                if (!busy || model.equals(fallbackModel) || tryNumber == MAX_TRIES) {
                    throw failure(e);
                }
                busy(model);
            }
        }
    }

    private synchronized String currentModel() {
        return currentModel;
    }

    private synchronized void answered(String model) {
        if (model.equals(currentModel)) {
            busyAnswersInARow = 0;
        }
    }

    private synchronized void busy(String model) {
        if (model.equals(currentModel) && ++busyAnswersInARow >= BUSY_ANSWERS_BEFORE_SWITCH) {
            log.warn("Gemini model {} was busy {} times in a row, using {} until the next restart",
                    model, busyAnswersInARow, fallbackModel);
            currentModel = fallbackModel;
        }
    }

    private String send(String model, String letterText, Duration timeLeft) {
        if (timeLeft.toMillis() <= 0) {
            throw timeout();
        }
        try {
            GenerateContentResponse response = client.models.generateContent(
                    model, "Letter text:\n<<<\n" + letterText + "\n>>>", config.toBuilder()
                            .httpOptions(HttpOptions.builder().timeout((int) timeLeft.toMillis())).build());
            return response.text();
        } catch (GenAiIOException e) {
            log.warn("Gemini call failed: {}", e.getCause() == null ? "I/O error" : e.getCause().getClass().getSimpleName());
            throw e.getCause() instanceof InterruptedIOException ? timeout()
                    : new AiException(HttpStatus.SERVICE_UNAVAILABLE, "Gemini could not be reached.");
        } catch (IllegalArgumentException e) {
            // The SDK throws this when Gemini stopped early, for example because of a safety filter.
            log.warn("Gemini returned no usable answer");
            throw new AiException(HttpStatus.BAD_GATEWAY, "Gemini returned no usable answer.");
        }
    }

    private static AiException failure(ApiException e) {
        return switch (e.code()) {
            case 429 -> new AiException(HttpStatus.TOO_MANY_REQUESTS,
                    "The Gemini limit is reached. Please try again later.");
            case 500, 503 -> new AiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Gemini is not available right now. Please try again later.");
            case 504 -> timeout();
            default -> new AiException(HttpStatus.BAD_GATEWAY,
                    "Gemini rejected the request. Check the API key and the model ID.");
        };
    }

    private static AiException timeout() {
        return new AiException(HttpStatus.GATEWAY_TIMEOUT, "Gemini did not answer in time. Please try again.");
    }
}
