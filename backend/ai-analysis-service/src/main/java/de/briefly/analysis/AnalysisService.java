package de.briefly.analysis;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.cfg.EnumFeature;
import tools.jackson.databind.json.JsonMapper;

/** Gets the raw answer, parses it strictly and validates it. Mock and Gemini answers take the same path. */
@Service
public class AnalysisService {

    private static final Logger log = LoggerFactory.getLogger(AnalysisService.class);

    /** Strict on purpose: a missing key, an unknown key or a wrong type is an error, not a silent null. */
    private static final JsonMapper STRICT_JSON = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES,
                    DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES,
                    DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(EnumFeature.FAIL_ON_NUMBERS_FOR_ENUMS)
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
            .build();

    private final LetterAnalyzer analyzer;
    private final AnalysisValidator validator;

    public AnalysisService(LetterAnalyzer analyzer, AnalysisValidator validator) {
        this.analyzer = analyzer;
        this.validator = validator;
    }

    public LetterAnalysis analyse(String letterText) {
        LetterAnalysis analysis = parse(analyzer.analyse(letterText));
        List<String> problems = validator.problems(analysis, letterText);
        if (!problems.isEmpty()) {
            log.warn("AI answer rejected: {}", problems);
            throw invalidAnswer();
        }
        return analysis;
    }

    private static LetterAnalysis parse(String json) {
        try {
            LetterAnalysis analysis = json == null ? null : STRICT_JSON.readValue(json, LetterAnalysis.class);
            if (analysis != null) {
                return analysis;
            }
            log.warn("AI answer rejected: empty");
        } catch (JacksonException e) {
            // Not the message: it can quote the answer, which describes a private letter.
            log.warn("AI answer rejected: not the expected JSON ({})", e.getClass().getSimpleName());
        }
        throw invalidAnswer();
    }

    private static AiException invalidAnswer() {
        return new AiException(HttpStatus.BAD_GATEWAY,
                "The AI answer did not pass the checks, so it is not shown. Please try again.");
    }
}
