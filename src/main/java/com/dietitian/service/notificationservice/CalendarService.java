package com.dietitian.service.notificationservice;

import com.dietitian.models.bookingmodels.ConsultationBooking;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Service
public class CalendarService {

    private static final DateTimeFormatter UTC_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");

    private static final int DEFAULT_DURATION_MINUTES = 60;

    @Value("${app.calendar.time-zone:Asia/Kolkata}")
    private String timeZone;

    @Value("${app.calendar.organizer-email}")
    private String organizerEmail;

    @Value("${app.calendar.organizer-name:Nutrition with Ruchika}")
    private String organizerName;

    public byte[] generateIcs(ConsultationBooking booking) {

        ZoneId zoneId = ZoneId.of(timeZone);

        LocalDateTime localStart = LocalDateTime.of(
                booking.getBookingDate(),
                booking.getSlotStartTime()
        );

        ZonedDateTime start = localStart.atZone(zoneId);
        ZonedDateTime end = start.plusMinutes(DEFAULT_DURATION_MINUTES);

        String uid = booking.getId()
                + "@nutritionwithruchika.com";

        String description = buildDescription(booking);

        String ics = String.join("\r\n",
                "BEGIN:VCALENDAR",
                "VERSION:2.0",
                "PRODID:-//Nutrition with Ruchika//Consultation//EN",
                "CALSCALE:GREGORIAN",
                "METHOD:REQUEST",
                "BEGIN:VEVENT",

                "UID:" + escape(uid),

                "DTSTAMP:" + formatUtc(ZonedDateTime.now(ZoneOffset.UTC)),

                "DTSTART:" + formatUtc(start.withZoneSameInstant(ZoneOffset.UTC)),
                "DTEND:" + formatUtc(end.withZoneSameInstant(ZoneOffset.UTC)),

                "SUMMARY:" + escape(
                        "Nutrition Consultation with Ruchika"
                ),

                "DESCRIPTION:" + escape(description),

                "LOCATION:" + escape(
                        booking.getMeetingLink() != null
                                ? booking.getMeetingLink()
                                : ""
                ),

                "ORGANIZER;CN=" + escape(organizerName)
                        + ":MAILTO:" + organizerEmail,

                "ATTENDEE;CN=" + escape(booking.getName())
                        + ";RSVP=TRUE:MAILTO:" + booking.getEmail(),

                "STATUS:CONFIRMED",

                "END:VEVENT",
                "END:VCALENDAR",
                ""
        );

        return ics.getBytes(StandardCharsets.UTF_8);
    }

    private String buildDescription(ConsultationBooking booking) {

        String meetingLink =
                booking.getMeetingLink() != null
                        ? booking.getMeetingLink()
                        : "Meeting link will be shared separately.";

        return "Consultation with Nutrition with Ruchika\\n"
                + "Client: " + booking.getName() + "\\n"
                + "Goal: " + booking.getGoal() + "\\n"
                + "Meeting link: " + meetingLink;
    }

    private String formatUtc(ZonedDateTime value) {
        return value
                .withZoneSameInstant(ZoneOffset.UTC)
                .format(UTC_FORMAT);
    }

    private String escape(String value) {
        if (value == null) {
            return "";
        }

        return value
                .replace("\\", "\\\\")
                .replace(";", "\\;")
                .replace(",", "\\,")
                .replace("\r\n", "\\n")
                .replace("\n", "\\n");
    }
}