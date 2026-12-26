package de.briefly.document;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/** Calls the AI Analysis Service. OpenFeign writes the HTTP code for this interface. */
@FeignClient(name = "ai-analysis-service", url = "${briefly.ai-analysis-url}")
public interface AiAnalysisClient {

    @PostMapping("/internal/analyse")
    LetterAnalysis analyse(@RequestBody AnalysisRequest request);

    record AnalysisRequest(String text) {
    }
}
