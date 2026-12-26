package de.briefly.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.validation.Validation;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;

/** Feeds good and broken AI answers through the strict parser and the rules of architecture.md 1.6 and 1.7. */
class AnalysisServiceTest {

    private static final String LETTER = """
            Finanzamt Hildesheim
            Steuernummer: 30/000/00000
            Bitte zahlen Sie 55,08 € bis zum 14.01.2027.
            """;
    private static final String VALID = """
            {"sender": "Finanzamt Hildesheim", "letterType": "TAX", "summary": "You owe tax.",
             "requiredAction": "Pay 55.08 EUR.", "deadline": "2027-01-14", "deadlineText": "bis zum 14.01.2027",
             "amount": 55.08, "requiredDocuments": [], "officeSearchQuery": "Finanzamt Hildesheim", "confidence": 0.9}""";

    private final AnalysisValidator validator =
            new AnalysisValidator(Validation.buildDefaultValidatorFactory().getValidator());

    @Test
    void acceptsAValidAnswer() {
        assertThat(analyse(VALID, LETTER).deadline()).isEqualTo(LocalDate.of(2027, 1, 14));
    }

    /** The real Gemini answers saved in milestone 1.2 must not be rejected by the checks. */
    @ParameterizedTest
    @ValueSource(strings = {"letter-01-finanzamt-unterlagen", "letter-03-beitragsservice-anmeldung",
            "letter-04-beitragsservice-festsetzung", "letter-05-krankenkasse-ratenzahlung",
            "letter-07-auslaenderbehoerde-termin", "letter-09-buergeramt-anmeldung",
            "letter-10-stadt-zweitwohnungsteuer"})
    void acceptsTheSavedGeminiAnswers(String letter) throws IOException {
        Path docs = Path.of("../../docs");
        String answer = Files.readString(docs.resolve("prompts/letter-analysis-v1/results/gemini-3.8-flash/" + letter + ".json"));
        assertThat(analyse(answer, Files.readString(docs.resolve("samples/letters/" + letter + ".txt")))).isNotNull();
    }

    /** Each line replaces one part of the valid answer. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "\"amount\": 55.08,                    | ``",                                  // missing key
            "\"amount\": 55.08                     | \"amount\": 55.08, \"extra\": 1",     // unknown key
            "\"amount\": 55.08                     | \"amount\": \"55.08\"",               // number as text
            "\"amount\": 55.08                     | \"amount\": 0",
            "\"amount\": 55.08                     | \"amount\": -5",
            "\"TAX\"                               | \"BILL\"",
            "\"TAX\"                               | 0",
            "\"TAX\"                               | null",
            "\"You owe tax.\"                      | \" \"",
            "\"Pay 55.08 EUR.\"                    | null",
            "\"2027-01-14\"                        | \"14.01.2027\"",
            "\"2027-01-14\"                        | \"\"",
            "\"2027-01-14\"                        | \"2027-02-30\"",
            "\"2027-01-14\"                        | \"2027-01-15\"",                      // not in the letter
            "\"bis zum 14.01.2027\"                | null",
            "\"bis zum 14.01.2027\"                | \"N/A\"",
            "[]                                    | null",
            "[]                                    | [\"\"]",
            "\"officeSearchQuery\": \"Finanzamt Hildesheim\" | \"officeSearchQuery\": \"\"",
            "0.9                                   | 1.2",
            "0.9                                   | null",
            "\"sender\": \"Finanzamt Hildesheim\"  | \"sender\": \"Unknown\"",             // but confidence 0.9
            "You owe tax.                          | Your tax number is 30/000/00000.",
            "You owe tax.                          | Pay to DE00 0000 0000 0000 0000 00."
    })
    void rejectsAnAnswerThatBreaksARule(String validPart, String brokenPart) {
        assertThat(VALID).contains(validPart);
        assertRejected(VALID.replace(validPart, brokenPart));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "null", "[]", "Sorry, I cannot help.", "{\"sender\": \"Finanz"})
    void rejectsAnAnswerThatIsNotTheExpectedJson(String answer) {
        assertRejected(answer);
    }

    @Test
    void rejectsAMissingAnswer() {
        assertRejected(null);
    }

    @ParameterizedTest
    @ValueSource(strings = {"14.1.2027", "14. 01. 2027", "14.01.27", "14. Januar 2027", "14.\nJanuar 2027",
            "14 January 2027", "January 14, 2027", "2027-01-14"})
    void findsTheDeadlineInOtherDateFormats(String printed) {
        assertThat(analyse(VALID, "Frist: " + printed + " (Eingang)").deadline()).isNotNull();
    }

    @Test
    void doesNotMistakeAnotherDateForTheDeadline() {
        String answer = VALID.replace("2027-01-14", "2027-01-04");
        assertThatThrownBy(() -> analyse(answer, "bis zum 14.1.2027")).isInstanceOf(AiException.class);
    }

    private LetterAnalysis analyse(String answer, String letter) {
        return new AnalysisService(text -> answer, validator).analyse(letter);
    }

    private void assertRejected(String answer) {
        assertThatThrownBy(() -> analyse(answer, LETTER))
                .isInstanceOfSatisfying(AiException.class, e -> assertThat(e.status()).isEqualTo(HttpStatus.BAD_GATEWAY));
    }
}
