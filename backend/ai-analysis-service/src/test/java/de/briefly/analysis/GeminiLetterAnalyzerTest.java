package de.briefly.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Runs the real Gemini SDK against a fake Gemini server on this machine. No quota is used. */
class GeminiLetterAnalyzerTest {

    private static final Path PROMPT = Path.of("../../docs/prompts/letter-analysis-v1");

    private static final String ANSWER = """
            {"candidates": [{"content": {"role": "model", "parts": [{"text": "{\\"sender\\": \\"Bürgeramt\\"}"}]},
             "finishReason": "STOP"}]}""";

    private final AtomicInteger requests = new AtomicInteger();
    private HttpServer server;
    private int status = 200;
    /** Statuses for the first requests; afterwards the server returns the status above. */
    private final Queue<Integer> firstStatuses = new ConcurrentLinkedQueue<>();
    private final List<String> models = new CopyOnWriteArrayList<>();
    private String answer = "";
    private long delayMillis;
    private String path;
    private String apiKey;
    private JsonNode body;

    @BeforeEach
    void startFakeGemini() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/", exchange -> {
            requests.incrementAndGet();
            path = exchange.getRequestURI().toString();
            apiKey = exchange.getRequestHeaders().getFirst("x-goog-api-key");
            models.add(path.replaceAll(".*/models/|:generateContent", ""));
            body = JsonMapper.shared().readTree(exchange.getRequestBody().readAllBytes());
            sleep(delayMillis);
            byte[] bytes = answer.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            Integer first = firstStatuses.poll();
            exchange.sendResponseHeaders(first == null ? status : first, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopFakeGemini() {
        server.stop(0);
    }

    @Test
    void sendsThePromptAndTheSchemaAndReturnsTheAnswerText() throws IOException {
        answer = ANSWER;

        assertThat(analyzer("test-key").analyse("Sehr geehrte Frau Muster")).isEqualTo("{\"sender\": \"Bürgeramt\"}");

        assertThat(path).isEqualTo("/v1beta/models/main-model:generateContent");
        assertThat(apiKey).isEqualTo("test-key");
        assertThat(body.at("/contents/0/parts/0/text").asString())
                .isEqualTo("Letter text:\n<<<\nSehr geehrte Frau Muster\n>>>");
        assertThat(body.at("/systemInstruction/parts/0/text").asString())
                .isEqualTo(Files.readString(PROMPT.resolve("system-instruction.md")));
        assertThat(body.at("/generationConfig/responseMimeType").asString()).isEqualTo("application/json");
        assertThat(body.at("/generationConfig/responseSchema")).isEqualTo(
                JsonMapper.shared().readTree(Files.readString(PROMPT.resolve("response-schema.json"))));
    }

    @ParameterizedTest
    @CsvSource({"500, 503", "504, 504", "400, 502", "403, 502", "404, 502"})
    void turnsAnErrorIntoAClearStatusAfterOneRequest(int geminiStatus, int expectedStatus) {
        status = geminiStatus;
        answer = "{\"error\": {\"code\": %d, \"message\": \"secret detail\", \"status\": \"X\"}}".formatted(geminiStatus);

        assertFailsWith(expectedStatus);
        assertThat(requests).hasValue(1);
    }

    @ParameterizedTest
    @CsvSource({"429, 429", "503, 503", "429, 503", "503, 429"})
    void switchesToTheFallbackModelAfterTwoBusyAnswersAndKeepsIt(int first, int second) throws IOException {
        answer = ANSWER;
        firstStatuses.addAll(List.of(first, second));
        GeminiLetterAnalyzer analyzer = analyzer("test-key");

        assertThat(analyzer.analyse("Text")).contains("Bürgeramt");
        assertThat(analyzer.analyse("Next letter")).contains("Bürgeramt");

        assertThat(models).containsExactly("main-model", "main-model", "fallback-model", "fallback-model");
    }

    @Test
    void keepsTheMainModelWhenASuccessComesBetweenTwoBusyAnswers() throws IOException {
        answer = ANSWER;
        firstStatuses.addAll(List.of(503, 200, 503, 200));
        GeminiLetterAnalyzer analyzer = analyzer("test-key");

        analyzer.analyse("Text");
        analyzer.analyse("Next letter");

        assertThat(models).hasSize(4).containsOnly("main-model");
    }

    @Test
    void startsWithTheMainModelAgainAfterARestart() throws IOException {
        answer = ANSWER;
        firstStatuses.addAll(List.of(503, 503));
        analyzer("test-key").analyse("Text");
        analyzer("test-key").analyse("Text");
        assertThat(models).containsExactly("main-model", "main-model", "fallback-model", "main-model");
    }

    @ParameterizedTest
    @ValueSource(ints = {429, 503})
    void reportsTheErrorWhenTheFallbackModelIsBusyToo(int busyStatus) {
        status = busyStatus;
        answer = "{\"error\": {\"code\": %d, \"message\": \"secret detail\"}}".formatted(busyStatus);
        assertFailsWith(busyStatus);
        assertThat(models).containsExactly("main-model", "main-model", "fallback-model");
    }

    @Test
    void usesOneTimeLimitForAllTriesTogether() {
        status = 503;
        delayMillis = 600; // the limit of 1 second ends during the second try
        assertFailsWith(504);
        assertThat(models).containsExactly("main-model", "main-model");
    }

    @Test
    void stopsWaitingAfterTheTimeout() {
        delayMillis = 3000;
        assertFailsWith(504);
        assertThat(requests).hasValue(1);
    }

    @Test
    void reportsAnUnreachableServer() {
        server.stop(0);
        assertFailsWith(503);
    }

    @Test
    void reportsAnAnswerThatWasBlocked() {
        answer = "{\"candidates\": [{\"finishReason\": \"SAFETY\"}]}";
        assertFailsWith(502);
    }

    @Test
    void refusesToStartWithoutAKey() {
        assertThatThrownBy(() -> analyzer("")).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("GEMINI_API_KEY");
    }

    private void assertFailsWith(int expectedStatus) {
        assertThatThrownBy(() -> analyzer("test-key").analyse("Text"))
                .isInstanceOfSatisfying(AiException.class, e -> {
                    assertThat(e.status().value()).isEqualTo(expectedStatus);
                    assertThat(e.getMessage()).doesNotContain("secret detail", "test-key");
                });
    }

    private GeminiLetterAnalyzer analyzer(String key) throws IOException {
        return new GeminiLetterAnalyzer(new AiProperties(PROMPT, null, new AiProperties.Gemini(
                key, "main-model", "fallback-model", "http://localhost:" + server.getAddress().getPort(), Duration.ofSeconds(1))));
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
