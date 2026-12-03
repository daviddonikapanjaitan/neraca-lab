package com.neracalab.backend.market;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.neracalab.backend.macro.source.FredSource;
import com.neracalab.backend.macro.source.MacroSource;
import com.neracalab.backend.market.InstrumentRepository.Instrument;
import com.neracalab.backend.price.InstrumentIngestion.InstrumentRef;
import com.neracalab.backend.price.PriceIngestionService.Result;
import com.neracalab.backend.technical.YahooChartClient;
import com.neracalab.backend.technical.engine.Candle;

/**
 * The ingestion of a Forex pair or commodity: the missing days only (with an overlap for the cleaning), no request when
 * the last completed day is stored, never today's unfinished bar, bad prints dropped and deleted; coal monthly from the
 * World Bank up to the month before; palm oil in ringgit as CPO=F x MYR=X. Yahoo Finance, the World Bank and the database
 * are mocks.
 */
class InstrumentIngestionServiceTest {

    private final InstrumentRepository repository = mock(InstrumentRepository.class);
    private final YahooChartClient yahoo = mock(YahooChartClient.class);
    private final WorldBankPinkSheetClient worldBank = mock(WorldBankPinkSheetClient.class);
    private final ImfPcpsClient imf = mock(ImfPcpsClient.class);
    private final FredSource fred = mock(FredSource.class);
    /** Friday 2026-10-16, 08:00 UTC: 09:00 in London, 04:00 in New York */
    private final Clock clock = Clock.fixed(Instant.parse("2026-10-16T08:00:00Z"), ZoneOffset.UTC);
    private final com.neracalab.backend.price.provider.FxRateProvider fx =
            mock(com.neracalab.backend.price.provider.FxRateProvider.class);
    private final InstrumentIngestionService service = new InstrumentIngestionService(repository, yahoo, worldBank, imf, fred, fx, clock);

    private static Instrument usdIdr(LocalDate last) {
        return new Instrument("USDIDR", 1, Market.FOREX, "USD/IDR", "yahoo", "IDR=X", "IDR", "IDR per USD", "DAILY",
                BigDecimal.ONE, new BigDecimal("0.03"), LocalDate.of(2001, 1, 1), null, last == null ? 0 : 100, null, last);
    }

    private static Instrument coal(LocalDate last) {
        return new Instrument("COAL", 5, Market.COMMODITY, "Coal (Newcastle)", "worldbank", "Coal, Australian", "USD",
                "USD per metric ton", "MONTHLY", new BigDecimal("0.01"), null, LocalDate.of(1979, 1, 1), null,
                last == null ? 0 : 500, null, last);
    }

    private static Instrument palmOilMyr(LocalDate last) {
        return new Instrument("PALM_OIL_MYR", 18, Market.COMMODITY, "Palm Oil (MYR)", "yahoo", "CPO=F*MYR=X", "MYR",
                "MYR per metric ton", "DAILY", BigDecimal.ONE, new BigDecimal("0.10"), LocalDate.of(2010, 6, 1), null,
                last == null ? 0 : 100, null, last);
    }

    private static Candle bar(String date, double close) {
        return Candle.daily(LocalDate.parse(date), close, close + 10, close - 10, close, close, 0);
    }

    @Test
    void theLastCompletedDayIsTheWeekdayBeforeTodayInTheMarketsZone() {
        when(repository.instrument(Market.FOREX, "USDIDR")).thenReturn(Optional.of(usdIdr(null)));
        InstrumentRef ref = InstrumentIngestionService.ref(usdIdr(null));
        assertThat(service.lastCompleted(ref)).isEqualTo(LocalDate.of(2026, 10, 15));
        assertThat(Market.lastCompletedDay(LocalDate.of(2026, 10, 19))).isEqualTo(LocalDate.of(2026, 10, 16));   // Monday
        assertThat(Market.lastCompletedDay(LocalDate.of(2026, 10, 18))).isEqualTo(LocalDate.of(2026, 10, 16));   // Sunday
        assertThat(Market.lastCompletedMonth(LocalDate.of(2026, 10, 16))).isEqualTo(LocalDate.of(2026, 9, 1));
    }

    @Test
    void upToDateMakesNoRequest() {
        when(repository.instrument(Market.FOREX, "USDIDR")).thenReturn(Optional.of(usdIdr(LocalDate.of(2026, 10, 15))));
        when(repository.latestDate("USDIDR")).thenReturn(Optional.of(LocalDate.of(2026, 10, 15)));
        Result result = service.ingest(InstrumentIngestionService.ref(usdIdr(null)), false);
        assertThat(result.requests()).isZero();
        verify(yahoo, never()).dailyBars(any(), any(), any(), any());
        verify(yahoo, never()).dailyBarsChecked(any(), any(), any(), any());
    }

    @Test
    void fetchesTheMissingDaysWithAnOverlapAndDropsBadPrints() {
        when(repository.instrument(Market.FOREX, "USDIDR")).thenReturn(Optional.of(usdIdr(LocalDate.of(2026, 10, 12))));
        when(repository.latestDate("USDIDR")).thenReturn(Optional.of(LocalDate.of(2026, 10, 12)),
                Optional.of(LocalDate.of(2026, 10, 15)));
        LocalDate from = LocalDate.of(2026, 9, 28);   // 14 days before the latest stored day
        when(yahoo.dailyBarsChecked(eq("IDR=X"), eq(Market.FOREX.zone()), eq(from), eq(LocalDate.of(2026, 10, 16))))
                .thenReturn(new YahooChartClient.Bars(List.of(bar("2026-10-09", 17900), bar("2026-10-12", 17910),
                        bar("2026-10-13", 15069.4), bar("2026-10-14", 17920), bar("2026-10-15", 17930),
                        bar("2026-10-16", 17950)), List.of()));
        when(repository.dates(eq("USDIDR"), any(), any())).thenReturn(Set.of(LocalDate.of(2026, 10, 9),
                LocalDate.of(2026, 10, 12), LocalDate.of(2026, 10, 13)));
        when(repository.delete("USDIDR", List.of(LocalDate.of(2026, 10, 13)))).thenReturn(1);
        when(repository.upsert(eq("USDIDR"), eq("yahoo"), anyList())).thenReturn(2);

        Result result = service.ingest(InstrumentIngestionService.ref(usdIdr(null)), false);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Candle>> stored = ArgumentCaptor.forClass(List.class);
        verify(repository).upsert(eq("USDIDR"), eq("yahoo"), stored.capture());
        // today's bar (16 Oct, still forming) and the bad print are not stored
        assertThat(stored.getValue()).extracting(Candle::date).containsExactly(LocalDate.of(2026, 10, 9),
                LocalDate.of(2026, 10, 12), LocalDate.of(2026, 10, 14), LocalDate.of(2026, 10, 15));
        assertThat(result.requestedFrom()).isEqualTo(from);
        assertThat(result.barsReceived()).isEqualTo(6);
        assertThat(result.barsSkipped()).isEqualTo(2);
        assertThat(result.inserted()).isEqualTo(2);
        assertThat(result.updated()).isEqualTo(1);   // the deleted bad print
        assertThat(result.latestTradingDate()).isEqualTo(LocalDate.of(2026, 10, 15));
    }

    @Test
    void coalIsMonthlyUpToTheMonthBefore() {
        when(repository.instrument(Market.COMMODITY, "COAL")).thenReturn(Optional.of(coal(LocalDate.of(2026, 8, 1))));
        when(repository.latestDate("COAL")).thenReturn(Optional.of(LocalDate.of(2026, 8, 1)),
                Optional.of(LocalDate.of(2026, 9, 1)));
        when(worldBank.monthly("Coal, Australian")).thenReturn(List.of(
                new WorldBankPinkSheetClient.MonthlyValue(LocalDate.of(2026, 7, 1), 131.9),
                new WorldBankPinkSheetClient.MonthlyValue(LocalDate.of(2026, 8, 1), 135.2),
                new WorldBankPinkSheetClient.MonthlyValue(LocalDate.of(2026, 9, 1), 147.1)));
        when(repository.dates(eq("COAL"), any(), any())).thenReturn(Set.of(LocalDate.of(2026, 8, 1)));
        when(repository.upsert(eq("COAL"), eq("worldbank"), anyList())).thenReturn(1);

        Result result = service.ingest(InstrumentIngestionService.ref(coal(null)), false);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Candle>> stored = ArgumentCaptor.forClass(List.class);
        verify(repository).upsert(eq("COAL"), eq("worldbank"), stored.capture());
        assertThat(stored.getValue()).extracting(Candle::date).containsExactly(LocalDate.of(2026, 8, 1),
                LocalDate.of(2026, 9, 1));
        Candle september = stored.getValue().getLast();
        assertThat(september.open()).isEqualTo(147.1);
        assertThat(september.high()).isEqualTo(147.1);
        assertThat(september.low()).isEqualTo(147.1);
        assertThat(result.inserted()).isEqualTo(1);
        verify(repository, never()).delete(any(), anyList());
    }

    /**
     * CPO=F (USD per tonne) times MYR=X of the same day; a day without a rate takes the last one up to 5 days before
     * (a Malaysian holiday), and a price whose last rate is older is not stored.
     */
    @Test
    void palmOilInRinggitIsTheUsdPriceTimesTheRateOfTheDay() {
        when(repository.instrument(Market.COMMODITY, "PALM_OIL_MYR")).thenReturn(Optional.of(palmOilMyr(LocalDate.of(2026, 10, 12))));
        when(repository.latestDate("PALM_OIL_MYR")).thenReturn(Optional.of(LocalDate.of(2026, 10, 12)),
                Optional.of(LocalDate.of(2026, 10, 15)));
        LocalDate from = LocalDate.of(2026, 9, 28);
        when(yahoo.dailyBars(eq("CPO=F"), eq(Market.COMMODITY.zone()), eq(from), eq(LocalDate.of(2026, 10, 16))))
                .thenReturn(List.of(bar("2026-09-28", 1100), bar("2026-10-13", 1140), bar("2026-10-14", 1150),
                        bar("2026-10-15", 1147.25)));
        when(yahoo.dailyBars(eq("MYR=X"), eq(Market.COMMODITY.zone()), eq(from.minusDays(5)), eq(LocalDate.of(2026, 10, 16))))
                .thenReturn(List.of(bar("2026-10-12", 4.08), bar("2026-10-13", 4.10), bar("2026-10-15", 4.0795)));
        when(repository.dates(eq("PALM_OIL_MYR"), any(), any())).thenReturn(Set.of());
        when(repository.upsert(eq("PALM_OIL_MYR"), eq("yahoo"), anyList())).thenReturn(3);

        service.ingest(InstrumentIngestionService.ref(palmOilMyr(null)), false);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Candle>> stored = ArgumentCaptor.forClass(List.class);
        verify(repository).upsert(eq("PALM_OIL_MYR"), eq("yahoo"), stored.capture());
        // 28 Sep has no rate within 5 days; 14 Oct takes the rate of 13 Oct
        assertThat(stored.getValue()).extracting(Candle::date).containsExactly(LocalDate.of(2026, 10, 13),
                LocalDate.of(2026, 10, 14), LocalDate.of(2026, 10, 15));
        assertThat(stored.getValue()).extracting(Candle::close).containsExactly(4674.0, 4715.0, 4680.2064);
        Candle last = stored.getValue().getLast();
        assertThat(last.high()).isEqualTo(4721.0014);   // (1,147.25 + 10) x 4.0795
        assertThat(last.low()).isEqualTo(4639.4114);    // (1,147.25 - 10) x 4.0795
    }

    /** Cobalt from the IMF and the wood pulp index from FRED: monthly bars dated on the 1st, up to the month before. */
    @Test
    void cobaltFromTheImfAndPulpFromFredAreMonthly() {
        Instrument cobalt = new Instrument("COBALT", 20, Market.COMMODITY, "Cobalt", "imf", "PCOBA", "USD", "USD per metric ton",
                "MONTHLY", new BigDecimal("0.01"), null, LocalDate.of(1992, 1, 1), null, 0, null, null);
        when(repository.instrument(Market.COMMODITY, "COBALT")).thenReturn(Optional.of(cobalt));
        when(repository.latestDate("COBALT")).thenReturn(Optional.empty(), Optional.of(LocalDate.of(2026, 9, 1)));
        when(imf.monthly("PCOBA")).thenReturn(List.of(
                new WorldBankPinkSheetClient.MonthlyValue(LocalDate.of(2026, 8, 1), 55860.0),
                new WorldBankPinkSheetClient.MonthlyValue(LocalDate.of(2026, 9, 1), 42212.62),
                new WorldBankPinkSheetClient.MonthlyValue(LocalDate.of(2026, 10, 1), 41000.0)));   // not final yet
        when(repository.dates(eq("COBALT"), any(), any())).thenReturn(Set.of());
        when(repository.upsert(eq("COBALT"), eq("imf"), anyList())).thenReturn(2);

        service.ingest(InstrumentIngestionService.ref(cobalt), false);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Candle>> stored = ArgumentCaptor.forClass(List.class);
        verify(repository).upsert(eq("COBALT"), eq("imf"), stored.capture());
        assertThat(stored.getValue()).extracting(Candle::date).containsExactly(LocalDate.of(2026, 8, 1), LocalDate.of(2026, 9, 1));
        assertThat(stored.getValue().getLast().low()).isEqualTo(42212.62);

        Instrument pulp = new Instrument("PULP", 21, Market.COMMODITY, "Wood Pulp (US PPI)", "fred", "WPU0911", "USD",
                "index, 1982 = 100", "MONTHLY", new BigDecimal("0.001"), null, LocalDate.of(1990, 1, 1), null, 0, null, null);
        when(repository.instrument(Market.COMMODITY, "PULP")).thenReturn(Optional.of(pulp));
        when(repository.latestDate("PULP")).thenReturn(Optional.of(LocalDate.of(2026, 8, 1)), Optional.of(LocalDate.of(2026, 9, 1)));
        when(fred.observations("WPU0911", LocalDate.of(2026, 8, 1))).thenReturn(List.of(
                new MacroSource.Observation(LocalDate.of(2026, 8, 1), new BigDecimal("219.930")),
                new MacroSource.Observation(LocalDate.of(2026, 9, 1), new BigDecimal("222.983"))));
        when(repository.dates(eq("PULP"), any(), any())).thenReturn(Set.of(LocalDate.of(2026, 8, 1)));
        when(repository.upsert(eq("PULP"), eq("fred"), anyList())).thenReturn(1);

        Result result = service.ingest(InstrumentIngestionService.ref(pulp), false);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Candle>> pulpBars = ArgumentCaptor.forClass(List.class);
        verify(repository).upsert(eq("PULP"), eq("fred"), pulpBars.capture());
        assertThat(pulpBars.getValue()).extracting(Candle::close).containsExactly(219.93, 222.983);
        assertThat(result.inserted()).isEqualTo(1);
    }

    @Test
    void theFirstRunLoadsTheWholeHistory() {
        when(repository.instrument(Market.FOREX, "USDIDR")).thenReturn(Optional.of(usdIdr(null)));
        when(repository.latestDate("USDIDR")).thenReturn(Optional.empty(), Optional.of(LocalDate.of(2026, 10, 15)));
        when(yahoo.dailyBarsChecked(eq("IDR=X"), any(), eq(LocalDate.of(2001, 1, 1)), any()))
                .thenReturn(new YahooChartClient.Bars(List.of(bar("2026-10-14", 17920), bar("2026-10-15", 17930)),
                        List.of()));
        when(repository.dates(eq("USDIDR"), any(), any())).thenReturn(Set.of());
        when(repository.upsert(eq("USDIDR"), eq("yahoo"), anyList())).thenReturn(2);
        Result result = service.ingest(InstrumentIngestionService.ref(usdIdr(null)), false);
        assertThat(result.fullHistory()).isTrue();
        assertThat(result.inserted()).isEqualTo(2);
    }

    /**
     * A currency pair's bar Yahoo sent with a close outside its own range (USD/IDR 2026-11-03: 17,472.20 under its low of
     * 17,786.60; 2026-11-04: 17,536.10 under 17,957.60) is not stored, and the stored copy is deleted.
     */
    @Test
    void aBarWithItsCloseOutsideItsRangeIsDeleted() {
        // the clock's 2026-10-16: the same two days moved into its window (13 and 14 Oct stored, then sent inconsistent)
        when(repository.instrument(Market.FOREX, "USDIDR")).thenReturn(Optional.of(usdIdr(LocalDate.of(2026, 10, 14))));
        when(repository.latestDate("USDIDR")).thenReturn(Optional.of(LocalDate.of(2026, 10, 14)),
                Optional.of(LocalDate.of(2026, 10, 15)));
        when(yahoo.dailyBarsChecked(eq("IDR=X"), eq(Market.FOREX.zone()), any(), any())).thenReturn(new YahooChartClient.Bars(
                List.of(bar("2026-10-12", 18113.9), bar("2026-10-15", 18049)),
                List.of(LocalDate.of(2026, 10, 13), LocalDate.of(2026, 10, 14))));
        when(repository.delete("USDIDR", List.of(LocalDate.of(2026, 10, 13), LocalDate.of(2026, 10, 14)))).thenReturn(2);
        when(repository.dates(eq("USDIDR"), any(), any())).thenReturn(Set.of(LocalDate.of(2026, 10, 12)));
        when(repository.upsert(eq("USDIDR"), eq("yahoo"), anyList())).thenReturn(1);

        Result result = service.ingest(InstrumentIngestionService.ref(usdIdr(null)), false);

        verify(repository).delete("USDIDR", List.of(LocalDate.of(2026, 10, 13), LocalDate.of(2026, 10, 14)));
        assertThat(result.updated()).isEqualTo(2);      // the two deleted bars
    }

    /**
     * A currency pair's day Yahoo sent inconsistent gets the ECB reference rate of that day (USD/IDR 2026-11-03 / 04:
     * 18,137 / 18,129), stored as one-value bars with source 'ecb' instead of being deleted; a day the ECB has no rate
     * for is still deleted.
     */
    @Test
    void anInconsistentForexDayIsFilledWithTheEcbRate() {
        when(fx.name()).thenReturn("ecb");
        when(repository.instrument(Market.FOREX, "USDIDR")).thenReturn(Optional.of(usdIdr(LocalDate.of(2026, 10, 12))));
        when(repository.latestDate("USDIDR")).thenReturn(Optional.of(LocalDate.of(2026, 10, 12)),
                Optional.of(LocalDate.of(2026, 10, 15)));
        when(yahoo.dailyBarsChecked(eq("IDR=X"), eq(Market.FOREX.zone()), any(), any())).thenReturn(new YahooChartClient.Bars(
                List.of(bar("2026-10-12", 18113.9), bar("2026-10-15", 18049)),
                List.of(LocalDate.of(2026, 10, 13), LocalDate.of(2026, 10, 14))));
        when(fx.fetch(eq("USD"), eq("IDR"), any(), any())).thenReturn(List.of(
                new com.neracalab.backend.price.provider.FxRateProvider.FxRate(LocalDate.of(2026, 10, 13),
                        new java.math.BigDecimal("18137"))));
        when(repository.delete("USDIDR", List.of(LocalDate.of(2026, 10, 14)))).thenReturn(1);
        when(repository.dates(eq("USDIDR"), any(), any())).thenReturn(Set.of(LocalDate.of(2026, 10, 12)));
        when(repository.upsert(eq("USDIDR"), eq("yahoo"), anyList())).thenReturn(1);
        when(repository.upsert(eq("USDIDR"), eq("ecb"), anyList())).thenReturn(1);

        Result result = service.ingest(InstrumentIngestionService.ref(usdIdr(null)), false);

        verify(repository).upsert("USDIDR", "ecb",
                List.of(Candle.daily(LocalDate.of(2026, 10, 13), 18137, 18137, 18137, 18137, 18137, 0)));
        verify(repository).delete("USDIDR", List.of(LocalDate.of(2026, 10, 14)));   // no ECB rate: deleted
        verify(repository, never()).delete("USDIDR", List.of(LocalDate.of(2026, 10, 13), LocalDate.of(2026, 10, 14)));
        assertThat(result.inserted()).isEqualTo(2);     // Yahoo's 15 Oct and the ECB's 13 Oct
        assertThat(result.updated()).isEqualTo(1);      // the deleted 14 Oct
    }

    /** The ECB not answering never fails the ingestion: the inconsistent days are deleted as before. */
    @Test
    void anEcbFailureLeavesTheInconsistentDaysEmpty() {
        when(fx.name()).thenReturn("ecb");
        when(repository.instrument(Market.FOREX, "USDIDR")).thenReturn(Optional.of(usdIdr(LocalDate.of(2026, 10, 14))));
        when(repository.latestDate("USDIDR")).thenReturn(Optional.of(LocalDate.of(2026, 10, 14)),
                Optional.of(LocalDate.of(2026, 10, 15)));
        when(yahoo.dailyBarsChecked(eq("IDR=X"), eq(Market.FOREX.zone()), any(), any())).thenReturn(new YahooChartClient.Bars(
                List.of(bar("2026-10-12", 18113.9), bar("2026-10-15", 18049)),
                List.of(LocalDate.of(2026, 10, 13), LocalDate.of(2026, 10, 14))));
        when(fx.fetch(any(), any(), any(), any())).thenThrow(new IllegalStateException("HTTP 522"));
        when(repository.delete("USDIDR", List.of(LocalDate.of(2026, 10, 13), LocalDate.of(2026, 10, 14)))).thenReturn(2);
        when(repository.dates(eq("USDIDR"), any(), any())).thenReturn(Set.of(LocalDate.of(2026, 10, 12)));
        when(repository.upsert(eq("USDIDR"), eq("yahoo"), anyList())).thenReturn(1);

        Result result = service.ingest(InstrumentIngestionService.ref(usdIdr(null)), false);

        verify(repository).delete("USDIDR", List.of(LocalDate.of(2026, 10, 13), LocalDate.of(2026, 10, 14)));
        verify(repository, never()).upsert(eq("USDIDR"), eq("ecb"), anyList());
        assertThat(result.updated()).isEqualTo(2);
    }

    private static com.neracalab.backend.price.provider.FxRateProvider.FxRate ecb(String date, double rate) {
        return new com.neracalab.backend.price.provider.FxRateProvider.FxRate(LocalDate.parse(date), BigDecimal.valueOf(rate));
    }

    /**
     * A Forex bad print the range check cannot see (USD/IDR 2026-12-02: Yahoo's one-value bar 17,852.40, the ECB 18,412,
     * the day before 18,249): the close 3% off the ECB rate of its day and off the previous close while the ECB rate moved
     * 0.3% - replaced by the ECB rate (source 'ecb'). Moved into the clock's window: 14 Oct; 13 Oct and 15 Oct are normal.
     */
    @Test
    void aForexCloseFarOffTheEcbRateIsReplacedByIt() {
        when(fx.name()).thenReturn("ecb");
        when(repository.instrument(Market.FOREX, "USDIDR")).thenReturn(Optional.of(usdIdr(LocalDate.of(2026, 10, 13))));
        when(repository.latestDate("USDIDR")).thenReturn(Optional.of(LocalDate.of(2026, 10, 13)),
                Optional.of(LocalDate.of(2026, 10, 15)));
        when(repository.closeBefore(eq("USDIDR"), any())).thenReturn(Optional.of(18300.0));
        when(yahoo.dailyBarsChecked(eq("IDR=X"), eq(Market.FOREX.zone()), any(), any())).thenReturn(new YahooChartClient.Bars(
                List.of(bar("2026-10-13", 18249), Candle.daily(LocalDate.of(2026, 10, 14), 17852.4, 17852.4, 17852.4,
                        17852.4, 17852.4, 0), bar("2026-10-15", 18431)),
                List.of()));
        when(fx.fetch(eq("USD"), eq("IDR"), any(), any())).thenReturn(List.of(
                ecb("2026-10-12", 18395), ecb("2026-10-13", 18361), ecb("2026-10-14", 18412), ecb("2026-10-15", 18405)));
        when(repository.dates(eq("USDIDR"), any(), any())).thenReturn(Set.of(LocalDate.of(2026, 10, 13)));
        when(repository.upsert(eq("USDIDR"), eq("yahoo"), anyList())).thenReturn(2);
        when(repository.upsert(eq("USDIDR"), eq("ecb"), anyList())).thenReturn(1);

        service.ingest(InstrumentIngestionService.ref(usdIdr(null)), false);

        verify(repository).upsert("USDIDR", "ecb",
                List.of(Candle.daily(LocalDate.of(2026, 10, 14), 18412, 18412, 18412, 18412, 18412, 0)));
        verify(repository).upsert("USDIDR", "yahoo", List.of(bar("2026-10-13", 18249), bar("2026-10-15", 18431)));
    }

    /**
     * Not flagged: a real move the ECB rate shows too (2.5% in a day), a lasting Yahoo - ECB gap (the previous close as
     * far off), and a day without an ECB rate. Consecutive bad prints (USD/IDR 2026-11-17 / 18 / 19) are each judged
     * against the ECB rate that replaced the one before.
     */
    @Test
    void onlyIsolatedClosesOffTheEcbRateAreBadPrints() {
        java.util.TreeMap<LocalDate, Double> ref = new java.util.TreeMap<>(java.util.Map.of(
                LocalDate.of(2026, 11, 16), 18259.0, LocalDate.of(2026, 11, 17), 18271.0,
                LocalDate.of(2026, 11, 18), 18254.0, LocalDate.of(2026, 11, 19), 18261.0,
                LocalDate.of(2026, 11, 20), 18720.0));
        // consecutive bad prints (17, 18, 19 Nov), then a real move of 2.5% the ECB rate shows too (20 Nov)
        assertThat(InstrumentIngestionService.offReference(List.of(bar("2026-11-16", 18222.4), bar("2026-11-17", 17595.4),
                bar("2026-11-18", 17660), bar("2026-11-19", 17637.2), bar("2026-11-20", 18700)), ref, 18249.0))
                .containsExactly(LocalDate.of(2026, 11, 17), LocalDate.of(2026, 11, 18), LocalDate.of(2026, 11, 19));
        // a lasting gap: the previous close as far off as the day's (2013-style), and a day without an ECB rate
        assertThat(InstrumentIngestionService.offReference(List.of(bar("2026-11-17", 17700), bar("2026-11-21", 17000)),
                ref, 17690.0)).isEmpty();
        // no ECB rates (the ECB did not answer): nothing judged
        assertThat(InstrumentIngestionService.offReference(List.of(bar("2026-11-17", 17595.4)), new java.util.TreeMap<>(),
                18249.0)).isEmpty();
    }
}
