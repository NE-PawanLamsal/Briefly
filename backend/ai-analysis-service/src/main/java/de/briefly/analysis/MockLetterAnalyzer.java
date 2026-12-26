package de.briefly.analysis;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Mock mode (NFR-07, the default): returns the saved answer of the matching sample letter and never calls Gemini.
 * Letters are compared by the words they share, so a photographed sample with small OCR mistakes is still recognised.
 */
@Component
@ConditionalOnProperty(name = "briefly.ai.mode", havingValue = "mock", matchIfMissing = true)
public class MockLetterAnalyzer implements LetterAnalyzer {

    private static final Logger log = LoggerFactory.getLogger(MockLetterAnalyzer.class);
    private static final double MIN_SIMILARITY = 0.6;

    /** For any other text. It follows the "unusable input" rule, so nobody mistakes it for a real analysis. */
    private static final String UNKNOWN_LETTER = """
            {"sender": "Unknown", "letterType": "OTHER",
             "summary": "Mock mode: this text is not one of the sample letters, so it was not analysed.",
             "requiredAction": "No action required.", "deadline": null, "deadlineText": null, "amount": null,
             "requiredDocuments": [], "officeSearchQuery": null, "confidence": 0}""";

    private record Sample(Set<String> words, String answer) {
    }

    private final List<Sample> samples = new ArrayList<>();

    public MockLetterAnalyzer(AiProperties properties) throws IOException {
        List<Path> letters;
        try (Stream<Path> files = Files.list(properties.samplesDir().resolve("letters"))) {
            letters = files.filter(file -> file.toString().endsWith(".txt")).sorted().toList();
        }
        for (Path letter : letters) {
            String answerFile = letter.getFileName().toString().replace(".txt", ".json");
            samples.add(new Sample(words(Files.readString(letter)),
                    Files.readString(properties.samplesDir().resolve("expected").resolve(answerFile))));
        }
        log.info("AI mode: mock, {} sample letters, Gemini is not called", samples.size());
    }

    @Override
    public String analyse(String letterText) {
        Set<String> words = words(letterText);
        String answer = UNKNOWN_LETTER;
        double best = MIN_SIMILARITY;
        for (Sample sample : samples) {
            double similarity = similarity(words, sample.words());
            if (similarity >= best) {
                best = similarity;
                answer = sample.answer();
            }
        }
        return answer;
    }

    /** Shared words divided by all words: 1 for the same letter, 0 for nothing in common. */
    static double similarity(Set<String> a, Set<String> b) {
        Set<String> shared = new HashSet<>(a);
        shared.retainAll(b);
        int all = a.size() + b.size() - shared.size();
        return all == 0 ? 0 : (double) shared.size() / all;
    }

    static Set<String> words(String text) {
        return Stream.of(text.toLowerCase(Locale.GERMAN).split("[^\\p{L}\\d]+"))
                .filter(word -> !word.isEmpty())
                .collect(Collectors.toSet());
    }
}
