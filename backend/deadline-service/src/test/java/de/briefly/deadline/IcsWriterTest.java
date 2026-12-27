package de.briefly.deadline;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import net.fortuna.ical4j.data.CalendarBuilder;
import net.fortuna.ical4j.model.Calendar;
import net.fortuna.ical4j.model.component.VEvent;
import org.junit.jupiter.api.Test;

class IcsWriterTest {

    private final IcsWriter writer = new IcsWriter();

    @Test
    void writesOneAllDayEvent() {
        Deadline deadline = new Deadline("Finanzamt Hildesheim", LocalDate.of(2026, 12, 31), "Send the documents.");
        assertThat(ics(deadline).split("\r\n")).contains("BEGIN:VCALENDAR", "VERSION:2.0", "BEGIN:VEVENT",
                "UID:" + deadline.getCalendarUid() + "@briefly", "SUMMARY:Finanzamt Hildesheim",
                "DESCRIPTION:Send the documents.", "DTSTART;VALUE=DATE:20261231", "DTEND;VALUE=DATE:20270101",
                "END:VEVENT", "END:VCALENDAR").doesNotHaveDuplicates();
    }

    @Test
    void leavesOutAMissingDescription() {
        assertThat(ics(new Deadline("Finanzamt", LocalDate.of(2027, 1, 14), null))).doesNotContain("DESCRIPTION");
    }

    @Test
    void writesTheSameFileEveryTime() {
        Deadline deadline = new Deadline("Finanzamt", LocalDate.of(2027, 1, 14), null);
        assertThat(ics(deadline)).isEqualTo(ics(deadline));
    }

    /** Text from a letter must stay text and never become a second event. */
    @Test
    void escapesSpecialCharactersAndLineBreaks() throws Exception {
        String title = "Stadt Hildesheim – Bürgeramt; Zimmer 1, 2 \\ " + "ä".repeat(80);
        String description = "1. Send it.\nEND:VEVENT\nBEGIN:VEVENT\nSUMMARY:Fake";
        byte[] file = writer.write(new Deadline(title, LocalDate.of(2027, 1, 14), description));

        Calendar calendar = new CalendarBuilder().build(new ByteArrayInputStream(file));
        assertThat(calendar.getComponents()).hasSize(1);
        VEvent event = (VEvent) calendar.getComponents().getFirst();
        assertThat(event.getSummary().getValue()).isEqualTo(title);
        assertThat(event.getDescription().getValue()).isEqualTo(description);
    }

    private String ics(Deadline deadline) {
        return new String(writer.write(deadline), StandardCharsets.UTF_8);
    }
}
