package de.briefly.deadline;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import net.fortuna.ical4j.data.CalendarOutputter;
import net.fortuna.ical4j.model.Calendar;
import net.fortuna.ical4j.model.component.VEvent;
import net.fortuna.ical4j.model.property.Description;
import net.fortuna.ical4j.model.property.DtEnd;
import net.fortuna.ical4j.model.property.DtStamp;
import net.fortuna.ical4j.model.property.DtStart;
import net.fortuna.ical4j.model.property.ProdId;
import net.fortuna.ical4j.model.property.Summary;
import net.fortuna.ical4j.model.property.Uid;
import net.fortuna.ical4j.model.property.immutable.ImmutableCalScale;
import net.fortuna.ical4j.model.property.immutable.ImmutableTransp;
import net.fortuna.ical4j.model.property.immutable.ImmutableVersion;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** Writes a deadline as a calendar file (iCalendar, RFC 5545) with one all-day event. */
@Component
public class IcsWriter {

    public byte[] write(Deadline deadline) {
        VEvent event = new VEvent(false);
        event.add(new Uid(deadline.getCalendarUid() + "@briefly"));
        event.add(new DtStamp(deadline.getCreatedAt()));
        // Dates without a time make an all-day event. The end date is not part of the event any more.
        event.add(new DtStart<>(deadline.getDate()));
        event.add(new DtEnd<>(deadline.getDate().plusDays(1)));
        event.add(new Summary(deadline.getTitle()));
        if (StringUtils.hasText(deadline.getDescription())) {
            event.add(new Description(deadline.getDescription()));
        }
        event.add(ImmutableTransp.TRANSPARENT); // the day stays "free" in the calendar

        Calendar calendar = new Calendar();
        calendar.add(new ProdId("-//Briefly//Deadline Service//EN"));
        calendar.add(ImmutableVersion.VERSION_2_0);
        calendar.add(ImmutableCalScale.GREGORIAN);
        calendar.add(event);

        ByteArrayOutputStream file = new ByteArrayOutputStream();
        try {
            new CalendarOutputter().output(calendar, file); // also validates the calendar
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return file.toByteArray();
    }
}
