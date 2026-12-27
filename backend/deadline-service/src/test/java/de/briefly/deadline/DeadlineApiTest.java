package de.briefly.deadline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** The two deadline endpoints. The database is replaced by a mock; tools/smoke-test checks the real one. */
@SpringBootTest(properties = "spring.autoconfigure.exclude="
        + "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
        + "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration,"
        + "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration")
@AutoConfigureMockMvc
class DeadlineApiTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DeadlineRepository deadlines;

    @Test
    void storesADeadlineAndReturnsItsId() throws Exception {
        when(deadlines.save(any())).thenAnswer(call -> {
            ReflectionTestUtils.setField(call.<Object>getArgument(0), "id", 7L);
            return call.getArgument(0);
        });

        create("{\"title\": \"Finanzamt\", \"date\": \"2027-01-14\", \"description\": \"Send documents\"}")
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"id\": 7, \"title\": \"Finanzamt\", \"date\": \"2027-01-14\","
                        + " \"description\": \"Send documents\"}"));

        ArgumentCaptor<Deadline> saved = ArgumentCaptor.forClass(Deadline.class);
        verify(deadlines).save(saved.capture());
        assertThat(saved.getValue().getDate()).isEqualTo(LocalDate.of(2027, 1, 14));
    }

    @Test
    void acceptsAPastDateAndNoDescription() throws Exception {
        when(deadlines.save(any())).thenAnswer(call -> call.getArgument(0));
        create("{\"title\": \"Finanzamt\", \"date\": \"2020-01-14\"}").andExpect(status().isCreated());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "{\"date\": \"2027-01-14\"}                    | title must not be blank",
            "{\"title\": \" \", \"date\": \"2027-01-14\"}  | title must not be blank",
            "{\"title\": \"Finanzamt\"}                    | date must not be null"})
    void namesTheInvalidField(String body, String detail) throws Exception {
        assertRejected(body).andExpect(jsonPath("$.detail").value(detail));
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"14.01.2027\"", "\"2027-02-30\"", "\"2027-01-14T10:00:00\"", "20000"})
    void rejectsADateThatIsNotACalendarDay(String date) throws Exception {
        assertRejected("{\"title\": \"Finanzamt\", \"date\": " + date + "}");
    }

    @Test
    void rejectsTextsThatAreTooLong() throws Exception {
        assertRejected("{\"title\": \"%s\", \"date\": \"2027-01-14\"}".formatted("a".repeat(201)));
        assertRejected("{\"title\": \"a\", \"date\": \"2027-01-14\", \"description\": \"%s\"}".formatted("a".repeat(5001)));
    }

    @Test
    void downloadsTheCalendarFile() throws Exception {
        when(deadlines.findById(7L)).thenReturn(Optional.of(new Deadline("Bürgeramt", LocalDate.of(2027, 1, 18), null)));
        mockMvc.perform(get("/api/deadlines/7/ics")).andExpect(status().isOk())
                .andExpect(content().contentType("text/calendar;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"deadline-7.ics\""))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("SUMMARY:Bürgeramt\r\n")));
    }

    @Test
    void returns404ForAnUnknownId() throws Exception {
        mockMvc.perform(get("/api/deadlines/8/ics")).andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("There is no deadline with the id 8."));
    }

    @Test
    void returns400ForAnIdThatIsNotANumber() throws Exception {
        mockMvc.perform(get("/api/deadlines/abc/ics")).andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    private ResultActions assertRejected(String body) throws Exception {
        ResultActions result = create(body).andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        verify(deadlines, never()).save(any());
        return result;
    }

    private ResultActions create(String body) throws Exception {
        return mockMvc.perform(post("/api/deadlines").contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
