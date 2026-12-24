package com.nisakhantalib.tooltrack.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Date formats for the pages, for example "24 Dec 2026" and "24 Dec 2026, 14:05". */
public final class Fmt {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH);

    private Fmt() { }

    public static String date(LocalDate d) { return d == null ? "" : d.format(DATE); }
    public static String dateTime(LocalDateTime t) { return t == null ? "" : t.format(DATE_TIME); }
}
