package de.briefly.analysis;

/** Turns a letter text into a raw JSON answer. The answer is not trusted until AnalysisService has checked it. */
public interface LetterAnalyzer {

    String analyse(String letterText);
}
