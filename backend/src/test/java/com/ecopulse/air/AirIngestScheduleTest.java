package com.ecopulse.air;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.config.FixedRateTask;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The job as Spring wires it in live mode. The test database has no stations, so nothing is fetched, and the
 * address points at a closed local port in any case.
 */
@SpringBootTest(properties = {"ecopulse.simulator.enabled=true", "ecopulse.air.source=live",
        "ecopulse.air.poll-interval=45m", "ecopulse.air.base-url=http://127.0.0.1:9"})
@ActiveProfiles("test")
class AirIngestScheduleTest {

    @Autowired private ScheduledTaskHolder scheduler;

    @Test
    void liveJobRunsAtThePollInterval() {
        assertTrue(scheduler.getScheduledTasks().stream()
                .map(t -> t.getTask())
                .filter(t -> t instanceof FixedRateTask && t.toString().contains("AirIngestJob"))
                .map(t -> ((FixedRateTask) t).getIntervalDuration())
                .anyMatch(Duration.ofMinutes(45)::equals));
    }

    @Test
    void settings_neverPollLiveFasterThan30Minutes() {
        assertEquals(Duration.ofMinutes(30).toMillis(),
                new AirSettings("LIVE", Duration.ofMinutes(1), "x").getIntervalMillis());
        assertEquals(Duration.ofMinutes(2).toMillis(),
                new AirSettings("simulated", Duration.ofMinutes(45), "x").getIntervalMillis());
        assertThrows(IllegalStateException.class, () -> new AirSettings("lvie", Duration.ofMinutes(30), "x"));
    }
}
