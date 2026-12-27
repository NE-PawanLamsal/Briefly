package de.briefly.document;

import java.time.LocalDate;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/** Calls the Deadline Service. */
@FeignClient(name = "deadline-service", url = "${briefly.deadline-url}")
public interface DeadlineClient {

    @PostMapping("/api/deadlines")
    SavedDeadline create(@RequestBody DeadlineRequest request);

    record DeadlineRequest(String title, LocalDate date, String description) {
    }
}
