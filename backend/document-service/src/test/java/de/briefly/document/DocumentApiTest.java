package de.briefly.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

/**
 * The endpoints for letters, with the real Feign clients against one fake server for the three other services.
 * The database is replaced by a mock; tools/smoke-test checks the real one.
 */
@SpringBootTest(properties = {"spring.cloud.openfeign.client.config.default.read-timeout=1000",
        "spring.cloud.openfeign.client.config.deadline-service.read-timeout=1000",
        "spring.cloud.openfeign.client.config.location-service.read-timeout=1000",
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
             "amount": 114.00, "requiredDocuments": ["Passport"], "officeSearchQuery": "Bürgeramt Köln", "confidence": 0.9}""";
    private static final String NO_DATE_NO_OFFICE = ANALYSIS
            .replace("\"2027-01-15\"", "null").replace("\"Bürgeramt Köln\"", "null");
    private static final String DEADLINE = """
            {"id": 7, "title": "Deadline: AOK Niedersachsen", "date": "2027-01-15", "description": "Pay."}""";
    private static final String OFFICE = """
            {"name": "Bürgeramt", "address": "Weg 1, 50667 Köln", "latitude": 50.9, "longitude": 6.9,
             "openingHours": null}""";

    private static final HttpServer SERVICES = startFakeServices();
    private static final AtomicInteger AI_REQUESTS = new AtomicInteger();
    private static volatile int aiStatus;
    private static volatile String aiAnswer;
    private static volatile long aiDelayMillis;
    private static volatile String aiRequest;
    private static final FakeService DEADLINE_SERVICE = new FakeService();
    private static final FakeService LOCATION_SERVICE = new FakeService();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DocumentRepository documents;

    @DynamicPropertySource
    static void useFakeServices(DynamicPropertyRegistry registry) {
        for (String name : List.of("briefly.ai-analysis-url", "briefly.deadline-url", "briefly.location-url")) {
            registry.add(name, () -> "http://localhost:" + SERVICES.getAddress().getPort());
        }
    }

    @AfterAll
    static void stopFakeServices() {
        SERVICES.stop(0);
    }

    @BeforeEach
    void reset() {
        AI_REQUESTS.set(0);
        aiStatus = 200;
        aiAnswer = ANALYSIS;
        aiDelayMillis = 0;
        DEADLINE_SERVICE.reset(201, DEADLINE);
        LOCATION_SERVICE.reset(200, OFFICE);
        when(documents.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void storesAndReturnsTheCombinedResult() throws Exception {
        submit(LETTER).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.text").value(LETTER))
                .andExpect(jsonPath("$.analysis.letterType").value("INSURANCE"))
                .andExpect(jsonPath("$.analysis.deadline").value("2027-01-15"))
                .andExpect(jsonPath("$.analysis.amount").value(114.00))
                .andExpect(jsonPath("$.analysis.requiredDocuments[0]").value("Passport"))
                .andExpect(jsonPath("$.analysis.officeSearchQuery").value("Bürgeramt Köln"))
                .andExpect(jsonPath("$.deadline.id").value(7))
                .andExpect(jsonPath("$.deadline.date").value("2027-01-15"))
                .andExpect(jsonPath("$.office.address").value("Weg 1, 50667 Köln"))
                .andExpect(jsonPath("$.office").value(Matchers.hasKey("openingHours")));

        assertThat(JsonMapper.shared().readTree(aiRequest))
                .isEqualTo(JsonMapper.shared().valueToTree(Map.of("text", LETTER)));
        ArgumentCaptor<Document> saved = ArgumentCaptor.forClass(Document.class);
        verify(documents).save(saved.capture());
        assertThat(saved.getValue().getText()).isEqualTo(LETTER);
        assertThat(saved.getValue().getAnalysis())
                .isEqualTo(JsonMapper.shared().readValue(ANALYSIS, LetterAnalysis.class));
        assertThat(saved.getValue().getDeadline().id()).isEqualTo(7);
        assertThat(saved.getValue().getOffice().name()).isEqualTo("Bürgeramt");
        assertThat(JsonMapper.shared().readTree(DEADLINE_SERVICE.request)).isEqualTo(JsonMapper.shared().valueToTree(
                Map.of("title", "Deadline: AOK Niedersachsen", "date", "2027-01-15", "description", "Pay.")));
        assertThat(LOCATION_SERVICE.query).isEqualTo("query=Bürgeramt Köln");
    }

    @Test
    void returnsNullAndCallsNobodyWhenTheLetterHasNoDateAndNoOffice() throws Exception {
        aiAnswer = NO_DATE_NO_OFFICE;
        submit(LETTER).andExpect(status().isCreated())
                .andExpect(jsonPath("$").value(Matchers.hasEntry("deadline", null)))
                .andExpect(jsonPath("$").value(Matchers.hasEntry("office", null)));
        assertThat(DEADLINE_SERVICE.requests).hasValue(0);
        assertThat(LOCATION_SERVICE.requests).hasValue(0);
    }

    @ParameterizedTest
    @CsvSource({"404", "429", "500", "503"})
    void keepsTheAnalysisWhenThereIsNoOffice(int locationStatus) throws Exception {
        LOCATION_SERVICE.reset(locationStatus, "{}");
        submit(LETTER).andExpect(status().isCreated())
                .andExpect(jsonPath("$.analysis.sender").value("AOK Niedersachsen"))
                .andExpect(jsonPath("$.deadline.id").value(7))
                .andExpect(jsonPath("$").value(Matchers.hasEntry("office", null)));
    }

    @Test
    void keepsTheAnalysisWhenTheDeadlineServiceFails() throws Exception {
        DEADLINE_SERVICE.reset(500, "{}");
        submit(LETTER).andExpect(status().isCreated())
                .andExpect(jsonPath("$.analysis.deadline").value("2027-01-15"))
                .andExpect(jsonPath("$").value(Matchers.hasEntry("deadline", null)))
                .andExpect(jsonPath("$.office.name").value("Bürgeramt"));
    }

    @Test
    void keepsTheAnalysisWhenTheOtherServicesAreTooSlow() throws Exception {
        DEADLINE_SERVICE.delayMillis = 2500;
        LOCATION_SERVICE.delayMillis = 2500;
        submit(LETTER).andExpect(status().isCreated())
                .andExpect(jsonPath("$").value(Matchers.hasEntry("deadline", null)))
                .andExpect(jsonPath("$").value(Matchers.hasEntry("office", null)));
    }

    @Test
    void shortensAVeryLongSenderForTheCalendarTitle() throws Exception {
        aiAnswer = ANALYSIS.replace("AOK Niedersachsen", "A".repeat(300));
        submit(LETTER).andExpect(status().isCreated());
        assertThat(JsonMapper.shared().readTree(DEADLINE_SERVICE.request).path("title").asString()).hasSize(200);
    }

    @Test
    void listsTheLettersNewestFirst() throws Exception {
        when(documents.findAll(Sort.by(Sort.Direction.DESC, "id")))
                .thenReturn(List.of(letter("second"), letter("first")));
        mockMvc.perform(get("/api/documents")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].text").value("second"))
                .andExpect(jsonPath("$[1].text").value("first"));
    }

    @Test
    void returnsOneLetter() throws Exception {
        when(documents.findById(3L)).thenReturn(Optional.of(letter(LETTER)));
        mockMvc.perform(get("/api/documents/3")).andExpect(status().isOk())
                .andExpect(jsonPath("$.text").value(LETTER))
                .andExpect(jsonPath("$.analysis.sender").value("AOK Niedersachsen"));
    }

    @Test
    void changesTheStatusToDoneAndBack() throws Exception {
        Document letter = letter(LETTER);
        when(documents.findById(3L)).thenReturn(Optional.of(letter));
        changeStatus("{\"status\": \"DONE\"}").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("DONE"));
        verify(documents).save(letter);
        changeStatus("{\"status\": \"OPEN\"}").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("OPEN"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"status\": null}", "{\"status\": \"LATER\"}", "{\"status\": 1}", "no json"})
    void rejectsAnInvalidStatus(String body) throws Exception {
        when(documents.findById(3L)).thenReturn(Optional.of(letter(LETTER)));
        changeStatus(body).andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        verify(documents, never()).save(any());
    }

    @Test
    void reportsAnUnknownLetter() throws Exception {
        mockMvc.perform(get("/api/documents/3")).andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("There is no letter with the id 3."));
        changeStatus("{\"status\": \"DONE\"}").andExpect(status().isNotFound());
        mockMvc.perform(get("/api/documents/abc")).andExpect(status().isBadRequest());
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
        assertThat(DEADLINE_SERVICE.requests).hasValue(0);
        assertThat(LOCATION_SERVICE.requests).hasValue(0);
        verify(documents, never()).save(any());
    }

    private ResultActions changeStatus(String body) throws Exception {
        return mockMvc.perform(patch("/api/documents/3/status").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static Document letter(String text) {
        return new Document(text, JsonMapper.shared().readValue(ANALYSIS, LetterAnalysis.class), null, null);
    }

    private ResultActions submit(String text) throws Exception {
        return mockMvc.perform(post("/api/documents").contentType(MediaType.APPLICATION_JSON)
                .content(JsonMapper.shared().writeValueAsString(Map.of("text", text))));
    }

    private static HttpServer startFakeServices() {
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
            server.createContext("/api/deadlines", exchange -> DEADLINE_SERVICE.answer(exchange));
            server.createContext("/api/offices", exchange -> LOCATION_SERVICE.answer(exchange));
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Answers with a chosen status, body and delay, and remembers what it was asked. */
    private static class FakeService {
        private final AtomicInteger requests = new AtomicInteger();
        private volatile int status;
        private volatile String answer;
        private volatile long delayMillis;
        private volatile String request;
        private volatile String query;

        void reset(int status, String answer) {
            this.requests.set(0);
            this.status = status;
            this.answer = answer;
            this.delayMillis = 0;
        }

        void answer(HttpExchange exchange) throws IOException {
            requests.incrementAndGet();
            query = exchange.getRequestURI().getQuery();
            request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            byte[] bytes = answer.getBytes(StandardCharsets.UTF_8);
            int answerStatus = status;
            sleep(delayMillis);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(answerStatus, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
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
