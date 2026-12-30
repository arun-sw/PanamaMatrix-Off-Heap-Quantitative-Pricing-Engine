
package com.panama.util;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Objects;

public final class DateTimeUtil {

    private static final ZoneId DEFAULT_ZONE =
            ZoneId.of("Asia/Kolkata");

    private static final DateTimeFormatter DEFAULT_FORMATTER =
            DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss");

    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private static final DateTimeFormatter TIME_FORMATTER =
            DateTimeFormatter.ofPattern("HH:mm:ss");

    private DateTimeUtil() {
        throw new UnsupportedOperationException(
                "Utility class cannot be instantiated."
        );
    }

    // Get current date and time.
    public static LocalDateTime now() {
        return LocalDateTime.now(DEFAULT_ZONE);
    }

    // Get current date.
    public static LocalDate today() {
        return LocalDate.now(DEFAULT_ZONE);
    }

    // Get current timestamp in UTC.
    public static Instant nowInstant() {
        return Instant.now();
    }

    // Get current date and time in UTC.
    public static LocalDateTime nowUtc() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }

    // Format LocalDateTime.
    public static String format(LocalDateTime dateTime) {

        Objects.requireNonNull(
                dateTime,
                "Date and time cannot be null."
        );

        return dateTime.format(DEFAULT_FORMATTER);
    }

    // Format date only.
    public static String formatDate(LocalDate date) {

        Objects.requireNonNull(
                date,
                "Date cannot be null."
        );

        return date.format(DATE_FORMATTER);
    }

    // Format time only.
    public static String formatTime(LocalDateTime dateTime) {

        Objects.requireNonNull(
                dateTime,
                "Date and time cannot be null."
        );

        return dateTime.format(TIME_FORMATTER);
    }

    // Format Instant using Indian Standard Time.
    public static String formatInstant(Instant instant) {

        Objects.requireNonNull(
                instant,
                "Instant cannot be null."
        );

        return DEFAULT_FORMATTER.format(
                instant.atZone(DEFAULT_ZONE)
        );
    }

    // Convert LocalDateTime to Instant.
    public static Instant toInstant(LocalDateTime dateTime) {

        Objects.requireNonNull(
                dateTime,
                "Date and time cannot be null."
        );

        return dateTime.atZone(DEFAULT_ZONE).toInstant();
    }

    // Convert Instant to LocalDateTime.
    public static LocalDateTime toLocalDateTime(Instant instant) {

        Objects.requireNonNull(
                instant,
                "Instant cannot be null."
        );

        return LocalDateTime.ofInstant(instant, DEFAULT_ZONE);
    }

    // Parse date and time.
    public static LocalDateTime parse(String dateTime) {

        if (dateTime == null || dateTime.isBlank()) {
            throw new IllegalArgumentException(
                    "Date and time string cannot be empty."
            );
        }

        try {
            return LocalDateTime.parse(
                    dateTime.trim(),
                    DEFAULT_FORMATTER
            );
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException(
                    "Invalid date format. Expected dd-MM-yyyy HH:mm:ss.",
                    exception
            );
        }
    }

    // Parse date.
    public static LocalDate parseDate(String date) {

        if (date == null || date.isBlank()) {
            throw new IllegalArgumentException(
                    "Date string cannot be empty."
            );
        }

        try {
            return LocalDate.parse(
                    date.trim(),
                    DATE_FORMATTER
            );
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException(
                    "Invalid date format. Expected dd-MM-yyyy.",
                    exception
            );
        }
    }

    // Calculate duration in milliseconds.
    public static long durationMillis(
            LocalDateTime start,
            LocalDateTime end) {

        Objects.requireNonNull(start, "Start time cannot be null.");
        Objects.requireNonNull(end, "End time cannot be null.");

        return Duration.between(start, end).toMillis();
    }

    // Calculate duration in seconds.
    public static long durationSeconds(
            Instant start,
            Instant end) {

        Objects.requireNonNull(start, "Start instant cannot be null.");
        Objects.requireNonNull(end, "End instant cannot be null.");

        return Duration.between(start, end).getSeconds();
    }

    // Check whether a date and time is in the past.
    public static boolean isPast(LocalDateTime dateTime) {

        Objects.requireNonNull(
                dateTime,
                "Date and time cannot be null."
        );

        return dateTime.isBefore(now());
    }

    // Check whether a date and time is in the future.
    public static boolean isFuture(LocalDateTime dateTime) {

        Objects.requireNonNull(
                dateTime,
                "Date and time cannot be null."
        );

        return dateTime.isAfter(now());
    }

    // Get configured time zone.
    public static ZoneId getDefaultZone() {
        return DEFAULT_ZONE;
    }
}
