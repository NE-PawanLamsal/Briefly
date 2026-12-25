package de.briefly.deadline;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@OpenAPIDefinition(info = @Info(title = "Briefly Deadline Service API", version = "0.1.0",
        description = "Stores deadlines and generates .ics calendar files."))
@SpringBootApplication
public class DeadlineApplication {

    public static void main(String[] args) {
        SpringApplication.run(DeadlineApplication.class, args);
    }
}
