package de.briefly.location;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * GET /api/offices against a fake Nominatim and a fake Overpass on this machine. The database is replaced by a map;
 * tools/smoke-test checks the real one.
 */
@SpringBootTest(properties = {"briefly.location.user-agent=Briefly-Test/1.0",
        "briefly.location.nominatim-timeout=700ms", "briefly.location.overpass-timeout=700ms",
        "spring.autoconfigure.exclude="
        + "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
        + "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration,"
        + "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration"})
@AutoConfigureMockMvc
class OfficeApiTest {

    /** Shortened copy of the real Nominatim answer. */
    private static final String FINANZAMT = """
            [{"category": "office", "type": "government", "name": "Finanzamt Hildesheim", "lat": "52.1583779",
              "lon": "9.9556836", "display_name": "Finanzamt Hildesheim, 22, Lüntzelstraße, Hildesheim, 31134, Deutschland",
              "address": {"office": "Finanzamt Hildesheim", "house_number": "22", "road": "Lüntzelstraße",
                          "city": "Hildesheim", "postcode": "31134"}}]""";
    private static final String HOURS = """
            {"elements": [{"tags": {"name": "Bäckerei", "opening_hours": "Mo-Su 06:00-18:00"}},
                          {"tags": {"name": "Finanzamt Hildesheim", "opening_hours": "Mo-Fr 08:00-12:00"}}]}""";

    private record Request(String userAgent, String text, long nanos) {
    }

    private static final List<Request> NOMINATIM = new CopyOnWriteArrayList<>();
    private static final List<Request> OVERPASS = new CopyOnWriteArrayList<>();
    private static final HttpServer OSM = startFakeOsm();
    private static volatile int nominatimStatus;
    private static volatile String nominatimAnswer;
    private static volatile long nominatimDelay;
    private static volatile int overpassStatus;
    private static volatile String overpassAnswer;

    private final Map<String, OfficeSearch> table = new ConcurrentHashMap<>();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OfficeSearchRepository cache;

    @DynamicPropertySource
    static void useFakeOsm(DynamicPropertyRegistry registry) {
        String url = "http://localhost:" + OSM.getAddress().getPort();
        registry.add("briefly.location.nominatim-url", () -> url);
        registry.add("briefly.location.overpass-url", () -> url);
    }

    @AfterAll
    static void stopFakeOsm() {
        OSM.stop(0);
    }

    @BeforeEach
    void reset() {
        NOMINATIM.clear();
        OVERPASS.clear();
        nominatimStatus = 200;
        nominatimAnswer = FINANZAMT;
        nominatimDelay = 0;
        overpassStatus = 200;
        overpassAnswer = HOURS;
        when(cache.findById(anyString())).thenAnswer(call -> Optional.ofNullable(table.get(call.<String>getArgument(0))));
        when(cache.save(any())).thenAnswer(call -> {
            OfficeSearch search = call.getArgument(0);
            table.put(search.getSearchKey(), search);
            return search;
        });
    }

    @Test
    void returnsAddressCoordinatesAndOpeningHours() throws Exception {
        find("Finanzamt Hildesheim").andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Finanzamt Hildesheim"))
                .andExpect(jsonPath("$.address").value("Lüntzelstraße 22, 31134 Hildesheim"))
                .andExpect(jsonPath("$.latitude").value(52.1583779))
                .andExpect(jsonPath("$.longitude").value(9.9556836))
                .andExpect(jsonPath("$.openingHours").value("Mo-Fr 08:00-12:00"));

        assertThat(NOMINATIM).singleElement().satisfies(request -> {
            assertThat(request.userAgent()).isEqualTo("Briefly-Test/1.0");
            assertThat(request.text()).contains("q=Finanzamt Hildesheim&", "countrycodes=de");
        });
        assertThat(OVERPASS).singleElement().satisfies(request -> {
            assertThat(request.userAgent()).isEqualTo("Briefly-Test/1.0");
            assertThat(request.text()).contains("around:150,52.1583779,9.9556836");
        });
    }

    @Test
    void addsTheCityOnlyIfItIsMissing() throws Exception {
        mockMvc.perform(get("/api/offices").param("query", "Finanzamt").param("city", "Hildesheim"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/offices").param("query", "Finanzamt Hildesheim").param("city", "Hildesheim"))
                .andExpect(status().isOk());
        assertThat(NOMINATIM).singleElement() // the second search is the same one, so it comes from the cache
                .satisfies(request -> assertThat(request.text()).contains("q=Finanzamt Hildesheim&"));
    }

    @Test
    void answersARepeatedSearchFromTheCache() throws Exception {
        find("Finanzamt Hildesheim").andExpect(status().isOk());
        find(" finanzamt  hildesheim ").andExpect(status().isOk())
                .andExpect(jsonPath("$.openingHours").value("Mo-Fr 08:00-12:00"));
        assertThat(NOMINATIM).hasSize(1);
        assertThat(OVERPASS).hasSize(1);
    }

    @Test
    void remembersThatAnOfficeWasNotFound() throws Exception {
        nominatimAnswer = "[]";
        for (int i = 0; i < 2; i++) {
            find("Bürgeramt Hildesheim").andExpect(status().isNotFound())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.detail").value("No matching office was found."));
        }
        assertThat(NOMINATIM).hasSize(1);
        assertThat(OVERPASS).isEmpty();
    }

    @Test
    void searchesAgainWhenTheCacheEntryIsTooOld() throws Exception {
        find("Finanzamt Hildesheim");
        ReflectionTestUtils.setField(table.get("finanzamt hildesheim"), "searchedAt", Instant.now().minus(Duration.ofDays(31)));
        find("Finanzamt Hildesheim").andExpect(status().isOk());
        assertThat(NOMINATIM).hasSize(2);
    }

    @Test
    void sendsAtMostOneNominatimRequestPerSecond() throws Exception {
        nominatimAnswer = "[]";
        runInParallel("Amt A", "Amt B", "Amt C");
        assertThat(NOMINATIM).hasSize(3);
        for (int i = 1; i < 3; i++) {
            assertThat(NOMINATIM.get(i).nanos() - NOMINATIM.get(i - 1).nanos())
                    .isGreaterThanOrEqualTo(TimeUnit.SECONDS.toNanos(1));
        }
    }

    @Test
    void searchesOnlyOnceForTwoRequestsAtTheSameTime() throws Exception {
        nominatimDelay = 200;
        runInParallel("Finanzamt Hildesheim", "Finanzamt Hildesheim");
        assertThat(NOMINATIM).hasSize(1);
    }

    @ParameterizedTest
    @CsvSource({"429, 429", "503, 503", "500, 503", "403, 502"})
    void reportsANominatimErrorAndDoesNotCacheIt(int osmStatus, int expectedStatus) throws Exception {
        nominatimStatus = osmStatus;
        assertSearchFailsWith(expectedStatus);
    }

    @Test
    void reportsATimeoutOfNominatim() throws Exception {
        nominatimDelay = 1500;
        assertSearchFailsWith(504);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"<html>", "{\"error\": 1}"})
    void reportsAnUnusableNominatimAnswer(String answer) throws Exception {
        nominatimAnswer = answer;
        assertSearchFailsWith(502);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"429 | {}", "504 | {}", "200 | <html>",
            "200 | {\"elements\": [], \"remark\": \"runtime error: Query timed out\"}"})
    void stillReturnsTheAddressWhenOverpassFails(int osmStatus, String answer) throws Exception {
        overpassStatus = osmStatus;
        overpassAnswer = answer;
        find("Finanzamt Hildesheim").andExpect(status().isOk())
                .andExpect(jsonPath("$.address").value("Lüntzelstraße 22, 31134 Hildesheim"))
                .andExpect(jsonPath("$.openingHours").value(Matchers.nullValue()));
        assertThat(table).isEmpty(); // so the next search asks for the hours again
    }

    @Test
    void neverShowsTheHoursOfANeighbour() throws Exception {
        overpassAnswer = "{\"elements\": [{\"tags\": {\"name\": \"Bäckerei\", \"opening_hours\": \"24/7\"}}]}";
        find("Finanzamt Hildesheim").andExpect(status().isOk())
                .andExpect(jsonPath("$").value(Matchers.hasKey("openingHours")))
                .andExpect(jsonPath("$.openingHours").value(Matchers.nullValue()));
    }

    @Test
    void rejectsInvalidParametersWithoutASearch() throws Exception {
        find(" ").andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("query must not be blank"));
        find("a".repeat(201)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("query size must be between 0 and 200"));
        mockMvc.perform(get("/api/offices")).andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        assertThat(NOMINATIM).isEmpty();
    }

    private void assertSearchFailsWith(int expectedStatus) throws Exception {
        find("Finanzamt Hildesheim").andExpect(status().is(expectedStatus))
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        assertThat(NOMINATIM).hasSize(1);
        assertThat(table).isEmpty();
    }

    private ResultActions find(String query) throws Exception {
        return mockMvc.perform(get("/api/offices").param("query", query));
    }

    private void runInParallel(String... queries) throws InterruptedException {
        ExecutorService threads = Executors.newFixedThreadPool(queries.length);
        for (String query : queries) {
            threads.submit(() -> find(query));
        }
        threads.shutdown();
        assertThat(threads.awaitTermination(15, TimeUnit.SECONDS)).isTrue();
    }

    private static HttpServer startFakeOsm() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            server.setExecutor(Executors.newCachedThreadPool());
            server.createContext("/search", exchange -> {
                record(NOMINATIM, exchange, exchange.getRequestURI().getRawQuery());
                int status = nominatimStatus;
                String answer = nominatimAnswer;
                sleep(nominatimDelay);
                answer(exchange, status, answer);
            });
            server.createContext("/api/interpreter", exchange -> {
                record(OVERPASS, exchange, new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                answer(exchange, overpassStatus, overpassAnswer);
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void record(List<Request> requests, HttpExchange exchange, String text) {
        requests.add(new Request(exchange.getRequestHeaders().getFirst("User-Agent"),
                URLDecoder.decode(text, StandardCharsets.UTF_8), System.nanoTime()));
    }

    private static void answer(HttpExchange exchange, int status, String answer) throws IOException {
        byte[] bytes = answer.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
