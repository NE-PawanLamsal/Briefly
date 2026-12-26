package de.briefly.analysis;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

/** POST /internal/analyse in mock mode, from the HTTP request to the JSON answer. */
@SpringBootTest(properties = {"briefly.ai.mode=mock", "spring.autoconfigure.exclude="
        + "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
        + "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration,"
        + "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration"})
@AutoConfigureMockMvc
class AnalysisApiTest {

    private static final Path SAMPLES = Path.of("../../docs/samples");

    @Autowired
    private MockMvc mockMvc;

    @ParameterizedTest
    @ValueSource(strings = {"letter-01-finanzamt-unterlagen", "letter-02-finanzamt-steuerbescheid",
            "letter-03-beitragsservice-anmeldung", "letter-04-beitragsservice-festsetzung",
            "letter-05-krankenkasse-ratenzahlung", "letter-06-krankenkasse-immatrikulation",
            "letter-07-auslaenderbehoerde-termin", "letter-08-auslaenderbehoerde-anhoerung",
            "letter-09-buergeramt-anmeldung", "letter-10-stadt-zweitwohnungsteuer"})
    void returnsTheExpectedJsonForEverySampleLetter(String letter) throws Exception {
        analyse(Files.readString(SAMPLES.resolve("letters").resolve(letter + ".txt")))
                .andExpect(status().isOk())
                .andExpect(content().json(
                        Files.readString(SAMPLES.resolve("expected").resolve(letter + ".json")), JsonCompareMode.STRICT));
    }

    @Test
    void recognisesASampleLetterWithOcrMistakes() throws Exception {
        String ocrText = Files.readString(SAMPLES.resolve("letters/letter-01-finanzamt-unterlagen.txt"))
                .replace("FIKTIVES TESTSCHREIBEN", "").replace("Unterlagen", "Unterlaqen").replace("\n", "  ");
        analyse(ocrText).andExpect(status().isOk()).andExpect(jsonPath("$.deadline").value("2027-01-14"));
    }

    @Test
    void doesNotInventAnAnswerForAnUnknownText() throws Exception {
        analyse("Sehr geehrte Damen und Herren, bitte zahlen Sie bis zum 14.01.2027 einen Betrag von 20 Euro.")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sender").value("Unknown"))
                .andExpect(jsonPath("$.deadline").value(Matchers.nullValue()))
                .andExpect(jsonPath("$.confidence").value(0));
    }

    @Test
    void rejectsAnEmptyTextWithProblemJson() throws Exception {
        analyse("  ").andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("text must not be blank"));
    }

    @Test
    void rejectsATextThatIsTooLong() throws Exception {
        analyse("a".repeat(20_001)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("text size must be between 0 and 20000"));
    }

    @Test
    void rejectsABrokenRequestBodyWithProblemJson() throws Exception {
        mockMvc.perform(post("/internal/analyse").contentType(MediaType.APPLICATION_JSON).content("{\"text\":"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    private ResultActions analyse(String text) throws Exception {
        return mockMvc.perform(post("/internal/analyse").contentType(MediaType.APPLICATION_JSON)
                .content(JsonMapper.shared().writeValueAsString(Map.of("text", text))));
    }
}
