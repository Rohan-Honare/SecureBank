package com.securebank.util;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Data is stored in UTC. "Today" and report buckets use Indian time. */
public final class BusinessTime {
    public static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    public static final String SQL_OFFSET = "+05:30";

    private BusinessTime() {}

    public static Instant startOf(LocalDate date) {
        return date.atStartOfDay(ZONE).toInstant();
    }

    public static Instant startOfToday(Instant now) {
        return startOf(LocalDate.ofInstant(now, ZONE));
    }
}
