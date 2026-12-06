package com.stockpulse.marketdata.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class MarketHoursService {

    public enum MarketStatus {
        PRE_OPEN,
        OPEN,
        CLOSED
    }

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final LocalTime OPEN_TIME = LocalTime.of(9, 15);
    private static final LocalTime CLOSE_TIME = LocalTime.of(15, 30);

    private final Clock clock;
    private final Set<LocalDate> holidays;

    public MarketHoursService(Clock clock,
            @Value("${app.market.holidays:}") String holidaysCsv) {
        this.clock = clock;
        this.holidays = Arrays.stream(holidaysCsv.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .map(LocalDate::parse)
                .collect(Collectors.toUnmodifiableSet());
    }

    public boolean isOpen() {
        return isOpen(Instant.now(clock));
    }

    public boolean isOpen(Instant instant) {
        return sessionState(instant) == MarketStatus.OPEN;
    }

    public MarketStatus status() {
        return sessionState(Instant.now(clock));
    }

    public boolean isTradingDay(LocalDate date) {
        return date.getDayOfWeek().getValue() <= 5 && !holidays.contains(date);
    }

    private MarketStatus sessionState(Instant instant) {
        ZonedDateTime ist = instant.atZone(IST);
        if (!isTradingDay(ist.toLocalDate())) {
            return MarketStatus.CLOSED;
        }
        LocalTime time = ist.toLocalTime();
        if (time.isBefore(OPEN_TIME)) {
            return MarketStatus.PRE_OPEN;
        }
        if (time.isBefore(CLOSE_TIME)) {
            return MarketStatus.OPEN;
        }
        return MarketStatus.CLOSED;
    }
}
