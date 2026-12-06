package com.stockpulse.marketdata;

import static org.assertj.core.api.Assertions.assertThat;

import com.stockpulse.marketdata.service.MarketHoursService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class MarketHoursServiceTest {

    private MarketHoursService serviceWith(String holidays) {
        return new MarketHoursService(Clock.fixed(fixedInstant(), ZoneOffset.UTC), holidays);
    }

    private Instant fixedInstant() {
        return LocalDateTime.of(2026, Month.JANUARY, 5, 10, 0)
                .atOffset(ZoneOffset.ofHoursMinutesSeconds(5, 30, 0))
                .toInstant();
    }

    @Test
    void weekdayInsideSessionIsOpen() {
        assertThat(serviceWith("").isOpen()).isTrue();
    }

    @Test
    void weekendIsClosed() {
        MarketHoursService service = new MarketHoursService(
                Clock.fixed(LocalDateTime.of(2026, Month.JANUARY, 3, 10, 0)
                                .atOffset(ZoneOffset.ofHoursMinutesSeconds(5, 30, 0))
                                .toInstant(),
                        ZoneOffset.UTC), "");
        assertThat(service.isOpen()).isFalse();
        assertThat(service.status()).isEqualTo(MarketHoursService.MarketStatus.CLOSED);
    }

    @Test
    void beforeOpenIsPreOpen() {
        MarketHoursService service = new MarketHoursService(
                Clock.fixed(LocalDateTime.of(2026, Month.JANUARY, 5, 9, 0)
                                .atOffset(ZoneOffset.ofHoursMinutesSeconds(5, 30, 0))
                                .toInstant(),
                        ZoneOffset.UTC), "");
        assertThat(service.status()).isEqualTo(MarketHoursService.MarketStatus.PRE_OPEN);
    }

    @Test
    void afterCloseIsClosed() {
        MarketHoursService service = new MarketHoursService(
                Clock.fixed(LocalDateTime.of(2026, Month.JANUARY, 5, 15, 45)
                                .atOffset(ZoneOffset.ofHoursMinutesSeconds(5, 30, 0))
                                .toInstant(),
                        ZoneOffset.UTC), "");
        assertThat(service.status()).isEqualTo(MarketHoursService.MarketStatus.CLOSED);
    }

    @Test
    void configuredHolidayIsClosed() {
        MarketHoursService service = new MarketHoursService(
                Clock.fixed(fixedInstant(), ZoneOffset.UTC), "2026-01-26, 2026-03-04");
        assertThat(service.isTradingDay(LocalDate.of(2026, 1, 26))).isFalse();
        assertThat(service.isTradingDay(LocalDate.of(2026, 1, 5))).isTrue();
    }
}
