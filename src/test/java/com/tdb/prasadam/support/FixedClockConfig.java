package com.tdb.prasadam.support;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Replaces the app's Clock with a fixed one, so "now" (and so "in the past" / "today") is deterministic. */
@TestConfiguration
public class FixedClockConfig {

    public static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    /** Change this if the brief's examples assume a different "today". */
    public static final LocalDateTime NOW = LocalDateTime.parse("2026-01-05T09:00:00");

    @Bean
    @Primary
    public Clock fixedClock() {
        return Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
    }
}
