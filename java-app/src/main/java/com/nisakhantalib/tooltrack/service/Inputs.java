package com.nisakhantalib.tooltrack.service;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;

/** Small helpers that turn raw form or JSON text into values, adding a message per bad field. */
final class Inputs {
    private Inputs() { }

    static String text(String value) {
        return value == null ? "" : value.trim();
    }

    static Integer integer(String value, String field, String message, Map<String, String> errors) {
        try {
            return Integer.valueOf(text(value));
        } catch (NumberFormatException e) {
            errors.put(field, message);
            return null;
        }
    }

    static LocalDate date(String value, String field, LocalDate notBefore, String pastMessage, Map<String, String> errors) {
        if (text(value).isEmpty()) {
            errors.put(field, "Enter a date");
            return null;
        }
        try {
            LocalDate d = LocalDate.parse(text(value));
            if (notBefore != null && d.isBefore(notBefore)) errors.put(field, pastMessage);
            return d;
        } catch (DateTimeParseException e) {
            errors.put(field, "Use the format YYYY-MM-DD");
            return null;
        }
    }

    static <E extends Enum<E>> E choice(Class<E> type, String value, String field, String message, Map<String, String> errors) {
        try {
            return Enum.valueOf(type, text(value).toUpperCase());
        } catch (IllegalArgumentException e) {
            errors.put(field, message);
            return null;
        }
    }
}
