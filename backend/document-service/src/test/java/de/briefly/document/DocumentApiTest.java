package de.briefly.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

/**
 * POST /api/documents with the real Feign client against a fake AI Analysis Service.
 * The database is replaced by a mock; tools/smoke-test checks the real one.
 */
@SpringBootTest(properties = {"spring.cloud.openfeign.client.config.default.read-timeout=1000",
        "spring.autoconfigure.exclude="
        + "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
        + "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration,"
        + "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration"})
@AutoConfigureMockMvc
class DocumentApiTest {

    private static final String LETTER = "Bitte überweisen Sie 114,00 € bis zum 15.01.2027.";
    private static final String ANALYSIS = """
            {"sender": "AOK Niedersachsen", "letterType": "INSURANCE", "summary": "You owe 114.00 EUR.",
             "requiredAction": "Pay.", "deadline": "2027-01-15", "deadlineText": "bis zum 15.01.2027",
             "amount": 114.00, "requiredDocuments": ["Passport"], "officeSearchQuery": null, "confidence": 0.9}""";

    private static final HttpServer AI_SERVICE = startFakeAiService();
    private static final AtomicInteger AI_REQUESTS = new AtomicInteger();
    private static volatile int aiStatus;
    private static volatile String aiAnswer;
    private static volatile long aiDelayMillis;
    private static volatile String aiRequest;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DocumentRepository documents;

    @DynamicPropertySource
    static void useFakeAiService(DynamicPropertyRegistry registry) {
        registry.add("briefly.ai-analysis-url", () -> "http://localhost:" + AI_SERVICE.getAddress().getPort());
    }

    @AfterAll
    static void stopFakeAiService() {
        AI_SERVICE.stop(0);
    }

    @BeforeEach
    void reset() {
        AI_REQUESTS.set(0);
        aiStatus = 200;
        aiAnswer = ANALYSIS;
        aiDelayMillis = 0;
        when(documents.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void storesTheLetterWithItsAnalysisAndReturnsBoth() throws Exception {
        submit(LETTER).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.text").value(LETTER))
                .andExpect(jsonPath("$.analysis.letterType").value("INSURANCE"))
                .andExpect(jsonPath("$.analysis.deadline").value("2027-01-15"))
                .andExpect(jsonPath("$.analysis.amount").value(114.00))
                .andExpect(jsonPath("$.analysis.requiredDocuments[0]").value("Passport"))
                .andExpect(jsonPath("$.analysis").value(Matchers.hasKey("officeSearchQuery")));

        assertThat(JsonMapper.shared().readTree(aiRequest))
                .isEqualTo(JsonMapper.shared().valueToTree(Map.of("text", LETTER)));
        ArgumentCaptor<Document> saved = ArgumentCaptor.forClass(Document.class);
        verify(documents).save(saved.capture());
        assertThat(saved.getValue().getText()).isEqualTo(LETTER);
        assertThat(saved.getValue().getAnalysis())
                .isEqualTo(JsonMapper.shared().readValue(ANALYSIS, LetterAnalysis.class));
    }

    @ParameterizedTest
    @CsvSource({"429, 429", "503, 503", "504, 504", "502, 502", "500, 502", "400, 502"})
    void passesOnAnAiErrorAndStoresNothing(int aiError, int expectedStatus) throws Exception {
        aiStatus = aiError;
        aiAnswer = "{\"detail\": \"internal detail\"}";
        assertFailsWith(expectedStatus);
    }

    @Test
    void storesNothingWhenTheAnswerIsNotJson() throws Exception {
        aiAnswer = "internal detail";
        assertFailsWith(502);
    }

    @Test
    void stopsWaitingWhenTheAiServiceIsTooSlow() throws Exception {
        aiDelayMillis = 2500;
        assertFailsWith(504);
    }

    @Test
    void rejectsAnEmptyTextWithoutCallingTheAiService() throws Exception {
        submit(" ").andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("text must not be blank"));
        assertThat(AI_REQUESTS).hasValue(0);
        verify(documents, never()).save(any());
    }

    @Test
    void rejectsATextThatIsTooLongWithoutCallingTheAiService() throws Exception {
        submit("a".repeat(20_001)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("text size must be between 0 and 20000"));
        assertThat(AI_REQUESTS).hasValue(0);
    }

    private void assertFailsWith(int expectedStatus) throws Exception {
        submit(LETTER).andExpect(status().is(expectedStatus))
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value(Matchers.not(Matchers.containsString("internal detail"))));
        assertThat(AI_REQUESTS).hasValue(1);
        verify(documents, never()).save(any());
    }

    private ResultActions submit(String text) throws Exception {
        return mockMvc.perform(post("/api/documents").contentType(MediaType.APPLICATION_JSON)
                .content(JsonMapper.shared().writeValueAsString(Map.of("text", text))));
    }

    private static HttpServer startFakeAiService() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            server.setExecutor(Executors.newCachedThreadPool());
            server.createContext("/internal/analyse", exchange -> {
                AI_REQUESTS.incrementAndGet();
                aiRequest = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                byte[] bytes = aiAnswer.getBytes(StandardCharsets.UTF_8);
                int status = aiStatus;
                sleep(aiDelayMillis);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(status, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
