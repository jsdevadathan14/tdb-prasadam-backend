package com.tdb.prasadam;

import static org.assertj.core.api.Assertions.assertThat;

import com.tdb.prasadam.support.ApiTestBase;
import com.tdb.prasadam.support.FixedClockConfig;
import java.time.Clock;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class TdbPrasadamBackendApplicationTests extends ApiTestBase {

    @Autowired
    Clock injectedClock;

    @Test
    @DisplayName("The application context loads (H2, Flyway, JPA validate)")
    void contextLoads() {
        assertThat(mvc).isNotNull();
    }

    @Test
    @DisplayName("Tests see the pinned clock in the business time zone")
    void clockIsPinned() {
        assertThat(injectedClock.getZone()).isEqualTo(FixedClockConfig.ZONE);
        assertThat(LocalDateTime.now(injectedClock)).isEqualTo(FixedClockConfig.NOW);
    }
}
