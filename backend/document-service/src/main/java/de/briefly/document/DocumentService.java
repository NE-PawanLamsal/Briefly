package de.briefly.document;

import feign.FeignException;
import java.net.SocketTimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** Coordinates a letter analysis. Deadline and location follow in milestone 3.2. */
@Service
public class DocumentService {

    private static final Logger log = LoggerFactory.getLogger(DocumentService.class);

    private final AiAnalysisClient aiAnalysis;
    private final DocumentRepository documents;

    public DocumentService(AiAnalysisClient aiAnalysis, DocumentRepository documents) {
        this.aiAnalysis = aiAnalysis;
        this.documents = documents;
    }

    /** Analyses first and stores afterwards, so a failed analysis leaves no half-finished letter behind. */
    public Document submit(String text) {
        return documents.save(new Document(text, analyse(text)));
    }

    private LetterAnalysis analyse(String text) {
        try {
            return aiAnalysis.analyse(new AiAnalysisClient.AnalysisRequest(text));
        } catch (FeignException e) {
            // Not the message: it can quote the answer, which describes a private letter.
            log.warn("AI Analysis Service failed: {} (HTTP status {})", e.getClass().getSimpleName(), e.status());
            throw failure(e);
        }
    }

    private static AnalysisFailedException failure(FeignException e) {
        boolean noAnswer = e.status() == -1; // Feign's value when there was no HTTP response at all
        if (e.status() == 429) {
            return new AnalysisFailedException(HttpStatus.TOO_MANY_REQUESTS,
                    "The analysis limit is reached. Please try again later.");
        }
        if (e.status() == 504 || noAnswer && e.getCause() instanceof SocketTimeoutException) {
            return new AnalysisFailedException(HttpStatus.GATEWAY_TIMEOUT,
                    "The analysis took too long. Please try again.");
        }
        if (e.status() == 503 || noAnswer) {
            return new AnalysisFailedException(HttpStatus.SERVICE_UNAVAILABLE,
                    "The analysis is not available right now. Please try again later.");
        }
        return new AnalysisFailedException(HttpStatus.BAD_GATEWAY,
                "The letter could not be analysed. Please try again.");
    }
}
