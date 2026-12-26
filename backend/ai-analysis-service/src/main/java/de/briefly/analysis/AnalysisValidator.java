package de.briefly.analysis;

import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/** Checks an answer against architecture.md 1.6 and 1.7. Problems name the field, never its content (privacy). */
@Component
public class AnalysisValidator {

    private static final BigDecimal MAX_CONFIDENCE_UNKNOWN_SENDER = new BigDecimal("0.3");

    /** The ways a date can be printed in a letter. */
    private static final List<DateTimeFormatter> PRINTED_DATES = Stream.of(
                    Stream.of("d.M.uuuu", "dd.MM.uuuu", "d.M.uu", "dd.MM.uu", "uuuu-MM-dd", "dd/MM/uuuu", "d.MMMM uuuu")
                            .map(pattern -> DateTimeFormatter.ofPattern(pattern, Locale.GERMAN)),
                    Stream.of("d MMMM uuuu", "MMMM d, uuuu")
                            .map(pattern -> DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH)))
            .flatMap(formats -> formats).toList();

    private static final Pattern IBAN = Pattern.compile("\\b[A-Z]{2}\\d{2}(\\s?\\d{4}){3,}");
    private static final Pattern IDENTIFIER_LINE = Pattern.compile(
            "(?m)^\\s*(?:Steuernummer|Steuer-ID|Beitragsnummer|Versichertennummer|Aktenzeichen|Geschäftszeichen"
                    + "|Kassenzeichen|Geburtsdatum)\\s*:\\s*(\\S.*?)\\s*$");

    private final Validator validator;

    public AnalysisValidator(Validator validator) {
        this.validator = validator;
    }

    /** Returns all broken rules; an empty list means the answer can be used. */
    public List<String> problems(LetterAnalysis analysis, String letterText) {
        List<String> problems = new ArrayList<>();
        validator.validate(analysis).forEach(violation ->
                problems.add(violation.getPropertyPath() + " " + violation.getMessage()));
        if (!problems.isEmpty()) {
            return problems; // the rules below need well-formed fields
        }
        if (analysis.deadline() != null && analysis.deadlineText() == null) {
            problems.add("deadlineText is missing although deadline is set");
        }
        if (analysis.deadline() != null && !isPrinted(analysis.deadline(), letterText)) {
            problems.add("deadline is not a date printed in the letter");
        }
        if (analysis.sender().equals("Unknown")
                && analysis.confidence().compareTo(MAX_CONFIDENCE_UNKNOWN_SENDER) > 0) {
            problems.add("confidence is too high for an unknown sender");
        }
        if (containsIdentifier(analysis.summary() + "\n" + analysis.requiredAction(), letterText)) {
            problems.add("summary or requiredAction contains a personal identifier");
        }
        return problems;
    }

    /** The model must never calculate or guess a deadline, so the date has to appear in the letter itself. */
    private static boolean isPrinted(LocalDate date, String letterText) {
        // OCR often adds spaces after the dots: "14. 01. 2027"
        String text = letterText.replaceAll("\\.\\s+", ".").replaceAll("\\s+", " ");
        return PRINTED_DATES.stream().anyMatch(format -> Pattern
                .compile("(?<!\\d)" + Pattern.quote(format.format(date)) + "(?!\\d)",
                        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
                .matcher(text).find());
    }

    private static boolean containsIdentifier(String output, String letterText) {
        return IBAN.matcher(output).find()
                || IDENTIFIER_LINE.matcher(letterText).results().anyMatch(line -> output.contains(line.group(1)));
    }
}
