package com.bayoumi.services.prayertimes;

import com.batoulapps.adhan.PrayerTimes;
import com.bayoumi.models.settings.PrayerTimeSettings;
import com.bayoumi.util.Utility;
import com.bayoumi.util.prayertimes.PrayerTimesUtil;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.zone.ZoneOffsetTransition;
import java.time.zone.ZoneRules;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Function;

public class PrayerTimesIcsExporter {

    public static final int MAX_RANGE_DAYS = 366;
    public static final int EVENT_DURATION_MINUTES = 20;
    private static final String CRLF = "\r\n";
    private static final DateTimeFormatter LOCAL_ICS_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss");
    private static final DateTimeFormatter DATE_ID_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter UTC_STAMP_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");

    public static final class DateRange {
        private final LocalDate startDate;
        private final LocalDate endDate;

        private DateRange(LocalDate startDate, LocalDate endDate) {
            this.startDate = startDate;
            this.endDate = endDate;
        }

        /**
         * Cases: null start/end, end before start, 1 day, 366 days (max allowed), 367+ days (rejected).
         */
        public static DateRange of(LocalDate startDate, LocalDate endDate) {
            if (startDate == null || endDate == null) {
                throw new IllegalArgumentException("Start and end dates are required.");
            }
            if (endDate.isBefore(startDate)) {
                throw new IllegalArgumentException("End date must not be before start date.");
            }
            long totalDays = ChronoUnit.DAYS.between(startDate, endDate) + 1;
            if (totalDays > MAX_RANGE_DAYS) {
                throw new IllegalArgumentException("Date range must not exceed " + MAX_RANGE_DAYS + " days.");
            }
            return new DateRange(startDate, endDate);
        }

        public LocalDate getStartDate() {
            return startDate;
        }

        public LocalDate getEndDate() {
            return endDate;
        }
    }

    public static final class ExportRequest {
        private final DateRange dateRange;
        private final ZoneId zoneId;
        private final String locationName;
        private final ResourceBundle bundle;

        public ExportRequest(DateRange dateRange, ZoneId zoneId, String locationName, ResourceBundle bundle) {
            this.dateRange = Objects.requireNonNull(dateRange, "dateRange must not be null");
            this.zoneId = Objects.requireNonNull(zoneId, "zoneId must not be null");
            this.locationName = locationName == null ? "" : locationName.trim();
            this.bundle = Objects.requireNonNull(bundle, "bundle must not be null");
        }

        public DateRange getDateRange() {
            return dateRange;
        }

        public ZoneId getZoneId() {
            return zoneId;
        }

        public String getLocationName() {
            return locationName;
        }

        public ResourceBundle getBundle() {
            return bundle;
        }
    }

    private PrayerTimesIcsExporter() {
    }

    public static void exportToFile(PrayerTimeSettings settings, ExportRequest request, File targetFile) throws IOException {
        Objects.requireNonNull(settings, "settings must not be null");
        Objects.requireNonNull(targetFile, "targetFile must not be null");
        String icsContent = buildIcs(
                request,
                date -> PrayerTimesUtil.getPrayerTimesToday(settings, toMiddayDate(date, request.getZoneId()))
        );
        try (BufferedWriter writer = Files.newBufferedWriter(targetFile.toPath(), StandardCharsets.UTF_8)) {
            writer.write(icsContent);
        }
    }

    public static String buildIcs(ExportRequest request, Function<LocalDate, PrayerTimes> prayerTimesProvider) {
        Objects.requireNonNull(request, "request must not be null");
        Objects.requireNonNull(prayerTimesProvider, "prayerTimesProvider must not be null");
        String stampUtc = UTC_STAMP_FORMATTER.format(LocalDateTime.ofInstant(Instant.now(), ZoneOffset.UTC));
        RenderContext context = new RenderContext(request, stampUtc);
        StringBuilder builder = new StringBuilder();
        appendCalendarHeader(builder, request.getZoneId());
        appendVTimezone(builder, request.getZoneId(), request.getDateRange());

        LocalDate current = request.getDateRange().getStartDate();
        LocalDate end = request.getDateRange().getEndDate();
        while (!current.isAfter(end)) {
            PrayerTimes prayerTimes = prayerTimesProvider.apply(current);
            appendDayEvents(builder, current, prayerTimes, context);
            current = current.plusDays(1);
        }
        builder.append("END:VCALENDAR").append(CRLF);
        return builder.toString();
    }

    public static String formatLocation(String city, String country) {
        String cleanCity = city == null ? "" : city.trim();
        String cleanCountry = country == null ? "" : country.trim();
        if (!cleanCity.isEmpty() && !cleanCountry.isEmpty()) {
            return cleanCity + ", " + cleanCountry;
        }
        return cleanCity.isEmpty() ? cleanCountry : cleanCity;
    }

    private static void appendCalendarHeader(StringBuilder builder, ZoneId zoneId) {
        builder.append("BEGIN:VCALENDAR").append(CRLF)
                .append("PRODID:-//Azkar App//Prayer Times//EN").append(CRLF)
                .append("VERSION:2.0").append(CRLF)
                .append("CALSCALE:GREGORIAN").append(CRLF)
                .append("METHOD:PUBLISH").append(CRLF)
                .append("X-WR-TIMEZONE:").append(zoneId.getId()).append(CRLF);
    }

    private static void appendVTimezone(StringBuilder builder, ZoneId zoneId, DateRange dateRange) {
        builder.append("BEGIN:VTIMEZONE").append(CRLF)
                .append("TZID:").append(zoneId.getId()).append(CRLF);
        ZoneRules rules = zoneId.getRules();
        Instant rangeStart = dateRange.getStartDate().atStartOfDay(zoneId).toInstant();
        Instant rangeEnd = dateRange.getEndDate().plusDays(1).atStartOfDay(zoneId).toInstant();
        List<ZoneOffsetTransition> transitions = collectRelevantTransitions(rules, rangeStart, rangeEnd);
        if (transitions.isEmpty()) {
            String offset = formatIcsOffset(rules.getOffset(rangeStart));
            appendTimezoneObservance(builder, "STANDARD", LocalDateTime.of(1970, 1, 1, 0, 0), offset, offset);
        } else {
            for (ZoneOffsetTransition transition : transitions) {
                String type = rules.isDaylightSavings(transition.getInstant()) ? "DAYLIGHT" : "STANDARD";
                appendTimezoneObservance(
                        builder,
                        type,
                        transition.getDateTimeBefore(),
                        formatIcsOffset(transition.getOffsetBefore()),
                        formatIcsOffset(transition.getOffsetAfter())
                );
            }
        }
        builder.append("END:VTIMEZONE").append(CRLF);
    }

    private static List<ZoneOffsetTransition> collectRelevantTransitions(ZoneRules rules, Instant start, Instant end) {
        List<ZoneOffsetTransition> result = new ArrayList<>();
        ZoneOffsetTransition prior = rules.previousTransition(start);
        if (prior != null) {
            result.add(prior);
        }
        ZoneOffsetTransition next = rules.nextTransition(start.minusMillis(1));
        while (next != null && next.getInstant().isBefore(end)) {
            result.add(next);
            next = rules.nextTransition(next.getInstant());
        }
        return result;
    }

    private static void appendTimezoneObservance(StringBuilder builder, String type, LocalDateTime dtStart,
                                                 String offsetFrom, String offsetTo) {
        builder.append("BEGIN:").append(type).append(CRLF)
                .append("DTSTART:").append(LOCAL_ICS_FORMATTER.format(dtStart)).append(CRLF)
                .append("TZOFFSETFROM:").append(offsetFrom).append(CRLF)
                .append("TZOFFSETTO:").append(offsetTo).append(CRLF)
                .append("END:").append(type).append(CRLF);
    }

    private static String formatIcsOffset(ZoneOffset offset) {
        int totalSeconds = offset.getTotalSeconds();
        if (totalSeconds == 0) {
            return "+0000";
        }
        String sign = totalSeconds >= 0 ? "+" : "-";
        int abs = Math.abs(totalSeconds);
        int hours = abs / 3600;
        int minutes = (abs % 3600) / 60;
        return String.format("%s%02d%02d", sign, hours, minutes);
    }

    private static void appendDayEvents(StringBuilder builder, LocalDate date, PrayerTimes prayerTimes,
                                        RenderContext context) {
        String dhuhrKey = date.getDayOfWeek() == DayOfWeek.FRIDAY ? "jummah" : "dhuhr";
        appendPrayerEvent(builder, new PrayerEventSpec(date, "fajr", "fajr", prayerTimes.fajr), context);
        appendPrayerEvent(builder, new PrayerEventSpec(date, "dhuhr", dhuhrKey, prayerTimes.dhuhr), context);
        appendPrayerEvent(builder, new PrayerEventSpec(date, "asr", "asr", prayerTimes.asr), context);
        appendPrayerEvent(builder, new PrayerEventSpec(date, "maghrib", "maghrib", prayerTimes.maghrib), context);
        appendPrayerEvent(builder, new PrayerEventSpec(date, "isha", "isha", prayerTimes.isha), context);
    }

    private static void appendPrayerEvent(StringBuilder builder, PrayerEventSpec spec, RenderContext context) {
        ExportRequest request = context.request;
        ResourceBundle bundle = request.getBundle();
        String title = Utility.toUTF(bundle.getString(spec.summaryKey));
        String description = String.format(Utility.toUTF(bundle.getString("prayerTimesExport.eventDescription")), title);
        LocalDateTime startTime = LocalDateTime.ofInstant(spec.prayerInstant.toInstant(), request.getZoneId());
        LocalDateTime endTime = startTime.plusMinutes(EVENT_DURATION_MINUTES);
        String tzId = request.getZoneId().getId();

        builder.append("BEGIN:VEVENT").append(CRLF)
                .append("UID:azkar-prayer-").append(DATE_ID_FORMATTER.format(spec.date))
                .append('-').append(spec.uidPrayerKey).append("@azkar.app").append(CRLF)
                .append("DTSTAMP:").append(context.stampUtc).append(CRLF)
                .append("DTSTART;TZID=").append(tzId).append(':').append(LOCAL_ICS_FORMATTER.format(startTime)).append(CRLF)
                .append("DTEND;TZID=").append(tzId).append(':').append(LOCAL_ICS_FORMATTER.format(endTime)).append(CRLF)
                .append("SUMMARY:").append(escapeIcsText(title)).append(CRLF)
                .append("DESCRIPTION:").append(escapeIcsText(description)).append(CRLF);
        if (!request.getLocationName().isEmpty()) {
            builder.append("LOCATION:").append(escapeIcsText(request.getLocationName())).append(CRLF);
        }
        builder.append("TRANSP:OPAQUE").append(CRLF)
                .append("END:VEVENT").append(CRLF);
    }

    private static final class RenderContext {
        private final ExportRequest request;
        private final String stampUtc;

        private RenderContext(ExportRequest request, String stampUtc) {
            this.request = request;
            this.stampUtc = stampUtc;
        }
    }

    private static final class PrayerEventSpec {
        private final LocalDate date;
        private final String uidPrayerKey;
        private final String summaryKey;
        private final Date prayerInstant;

        private PrayerEventSpec(LocalDate date, String uidPrayerKey, String summaryKey, Date prayerInstant) {
            this.date = date;
            this.uidPrayerKey = uidPrayerKey;
            this.summaryKey = summaryKey;
            this.prayerInstant = prayerInstant;
        }
    }

    private static Date toMiddayDate(LocalDate date, ZoneId zoneId) {
        // Midday avoids midnight DST gaps shifting Adhan's DateComponents to an adjacent day.
        return Date.from(date.atTime(12, 0).atZone(zoneId).toInstant());
    }

    private static String escapeIcsText(String text) {
        return text.replace("\\", "\\\\")
                .replace(";", "\\;")
                .replace(",", "\\,")
                .replace("\r\n", "\\n")
                .replace("\r", "\\n")
                .replace("\n", "\\n");
    }
}
