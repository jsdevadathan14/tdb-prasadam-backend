package com.tdb.prasadam.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The single source of "now". Inject {@link Clock} and call {@code LocalDateTime.now(clock)} /
 * {@code Instant.now(clock)}; never the no-argument {@code now()}. Tests replace this bean with a fixed clock.
 */
@Configuration
public class TimeConfig {

    @Bean
    public Clock clock(@Value("${app.time-zone:Asia/Kolkata}") String timeZone) {
        return Clock.system(ZoneId.of(timeZone));
    }
}
