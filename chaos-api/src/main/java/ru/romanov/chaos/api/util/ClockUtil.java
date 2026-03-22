package ru.romanov.chaos.api.util;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Component
public final class ClockUtil {

    private static Clock clock;

    @Autowired
    public ClockUtil(Clock clock) {
        ClockUtil.clock = clock;
    }

    public static LocalDateTime now() {
        return clock.instant().atZone(ZoneOffset.UTC).toLocalDateTime();
    }
}
