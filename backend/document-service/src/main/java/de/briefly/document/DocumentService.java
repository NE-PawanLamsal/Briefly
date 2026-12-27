package de.briefly.document;

import feign.FeignException;
import java.net.SocketTimeoutException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** The Analysis Orchestrator: calls AI, then Deadline, then Location, and stores the combined result. */
@Service
public class DocumentService {

    private static final Logger log = LoggerFactory.getLogger(DocumentService.class);

    /** Limits of POST /api/deadlines. */
    private static final int MAX_TITLE = 200;
    private static final int MAX_DESCRIPTION = 5_000;

    private final AiAnalysisClient aiAnalysis;
    private final DeadlineClient deadlines;
    private final LocationClient locations;
    private final DocumentRepository documents;

    public DocumentService(AiAnalysisClient aiAnalysis, DeadlineClient deadlines, LocationClient locations,
            DocumentRepository documents) {
        this.aiAnalysis = aiAnalysis;
        this.deadlines = deadlines;
        this.locations = locations;
        this.documents = documents;
    }

    /** Analyses first and stores afterwards, so a failed analysis leaves no half-finished letter behind. */
    public Document submit(String text) {
        LetterAnalysis analysis = analyse(text);
        SavedDeadline deadline = saveDeadline(analysis);
        Office office = findOffice(analysis);
        Document document = documents.save(new Document(text, analysis, deadline, office));
        log.info("Letter {} stored", document.getId());
        return document;
    }

    /** All letters, the newest first. */
    public List<Document> list() {
        return documents.findAll(Sort.by(Sort.Direction.DESC, "id"));
    }

    public Document get(long id) {
        return documents.findById(id).orElseThrow(() -> new DocumentNotFoundException(id));
    }

    public Document changeStatus(long id, DocumentStatus status) {
        Document document = get(id);
        document.setStatus(status);
        return documents.save(document);
    }

    /** The analysis is the important part, so a problem here only leaves the deadline out. */
    private SavedDeadline saveDeadline(LetterAnalysis analysis) {
        if (analysis.deadline() == null) {
            log.info("Deadline Service not called: the letter has no fixed date");
            return null;
        }
        try {
            SavedDeadline saved = deadlines.create(new DeadlineClient.DeadlineRequest(
                    shorten("Deadline: " + analysis.sender(), MAX_TITLE), analysis.deadline(),
                    shorten(analysis.requiredAction(), MAX_DESCRIPTION)));
            log.info("Deadline Service answered: deadline saved");
            return saved;
        } catch (FeignException e) {
            logFailure("Deadline Service", e);
            return null;
        }
    }

    /** As above: without an office the user still gets the analysis. */
    private Office findOffice(LetterAnalysis analysis) {
        if (analysis.officeSearchQuery() == null) {
            log.info("Location Service not called: the letter names no office to visit");
            return null;
        }
        try {
            Office office = locations.find(analysis.officeSearchQuery());
            log.info("Location Service answered: office found");
            return office;
        } catch (FeignException.NotFound e) {
            log.info("Location Service answered: no matching office");
            return null;
        } catch (FeignException e) {
            logFailure("Location Service", e);
            return null;
        }
    }

    private static String shorten(String text, int maxLength) {
        return text.length() <= maxLength ? text : text.substring(0, maxLength - 1) + "…";
    }

    /** Not the message: it can quote the request or the answer, which describe a private letter. */
    private static void logFailure(String service, FeignException e) {
        log.warn("{} failed: {} (HTTP status {})", service, e.getClass().getSimpleName(), e.status());
    }

    private LetterAnalysis analyse(String text) {
        try {
            LetterAnalysis analysis = aiAnalysis.analyse(new AiAnalysisClient.AnalysisRequest(text));
            log.info("AI Analysis Service answered: letter analysed");
            return analysis;
        } catch (FeignException e) {
            logFailure("AI Analysis Service", e);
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
