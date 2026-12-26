package de.briefly.analysis;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.OptBoolean;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * The analysis of one letter: exactly the fields of architecture.md 1.6.
 * The annotations check single fields; AnalysisValidator checks the rules that need more than one value.
 */
public record LetterAnalysis(
        @NotBlank String sender,
        @NotNull LetterType letterType,
        @NotBlank String summary,
        @NotBlank String requiredAction,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "uuuu-MM-dd", lenient = OptBoolean.FALSE) LocalDate deadline,
        @Pattern(regexp = REAL_VALUE) String deadlineText,
        @Positive @Digits(integer = 9, fraction = 2) BigDecimal amount,
        @NotNull List<@NotNull @Pattern(regexp = REAL_VALUE) String> requiredDocuments,
        @Pattern(regexp = REAL_VALUE) String officeSearchQuery,
        @NotNull @DecimalMin("0") @DecimalMax("1") BigDecimal confidence) {

    /** Not empty and not a placeholder such as "N/A". A missing value has to be null (null passes this check). */
    static final String REAL_VALUE = "(?is)(?!\\s*(n/?a|null|none|-)?\\s*$).+";
}
