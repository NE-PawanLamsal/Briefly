package de.briefly.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** Checks which paths the gateway forwards, with one fake service behind all routes. */
@SpringBootTest
@AutoConfigureMockMvc
class GatewayRoutingTest {

    private static final HttpServer SERVICE = startFakeService();
    private static final List<String> FORWARDED = new CopyOnWriteArrayList<>();
    private static volatile int serviceStatus;

    @Autowired
    private MockMvc mockMvc;

    @DynamicPropertySource
    static void useFakeService(DynamicPropertyRegistry registry) {
        for (String name : List.of("DOCUMENT_SERVICE_URL", "DEADLINE_SERVICE_URL", "LOCATION_SERVICE_URL")) {
            registry.add(name, () -> "http://localhost:" + SERVICE.getAddress().getPort());
        }
    }

    @AfterAll
    static void stopFakeService() {
        SERVICE.stop(0);
    }

    @BeforeEach
    void reset() {
        FORWARDED.clear();
    }

    @ParameterizedTest
    @CsvSource({"201", "400", "503"})
    void forwardsALetterAndReturnsTheAnswerUnchanged(int status) throws Exception {
        serviceStatus = status;
        mockMvc.perform(post("/api/documents").contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"Prüfung\"}"))
                .andExpect(status().is(status))
                .andExpect(content().json("{\"answer\":\"für dich\"}"));
        assertThat(FORWARDED).containsExactly("POST /api/documents {\"text\":\"Prüfung\"}");
    }

    @Test
    void forwardsPathsBelowDocuments() throws Exception {
        serviceStatus = 200;
        mockMvc.perform(get("/api/documents/7")).andExpect(status().isOk());
        mockMvc.perform(patch("/api/documents/7/status").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk());
        assertThat(FORWARDED).containsExactly("GET /api/documents/7 ", "PATCH /api/documents/7/status {}");
    }

    @Test
    void forwardsDeadlines() throws Exception {
        serviceStatus = 200;
        mockMvc.perform(post("/api/deadlines").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isOk());
        mockMvc.perform(get("/api/deadlines/1/ics")).andExpect(status().isOk());
        assertThat(FORWARDED).containsExactly("POST /api/deadlines {}", "GET /api/deadlines/1/ics ");
    }

    @Test
    void forwardsAnOfficeSearchWithItsParameters() throws Exception {
        serviceStatus = 200;
        mockMvc.perform(get("/api/offices").queryParam("query", "Bürgeramt Hildesheim")).andExpect(status().isOk());
        assertThat(FORWARDED).containsExactly("GET /api/offices?query=B%C3%BCrgeramt%20Hildesheim ");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/internal/analyse", "/api/documentsX", "/api/unknown"})
    void doesNotForwardOtherPaths(String path) throws Exception {
        mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound());
        assertThat(FORWARDED).isEmpty();
    }

    private static HttpServer startFakeService() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            server.createContext("/", exchange -> {
                FORWARDED.add(exchange.getRequestMethod() + " " + exchange.getRequestURI() + " "
                        + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                byte[] bytes = "{\"answer\":\"für dich\"}".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(serviceStatus, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
