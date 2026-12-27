package de.briefly.location;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Splits names into lower-case words, so "Finanzamt  Hildesheim" and "finanzamt hildesheim" are the same. */
final class Words {

    private Words() {
    }

    static List<String> of(String text) {
        return Arrays.stream(text.toLowerCase(Locale.GERMAN).split("[^\\p{L}\\d]+"))
                .filter(word -> !word.isEmpty()).toList();
    }
}
