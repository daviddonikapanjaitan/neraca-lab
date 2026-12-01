package com.neracalab.backend.price;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * The counts of V1.0.64__data_KSEI_registry_shares.sql: KSEI's registry and a second record agree on each. Against the
 * Docker Postgres; a company that is not stored is skipped.
 */
@SpringBootTest
class KseiRegistrySharesTest {

    @Autowired
    private JdbcClient jdbc;

    @Test
    void theSecondRecordsGiveTheRegistrysCounts() {
        assertThat(2_500_162_344L + 14_505_112_734L).isEqualTo(17_005_275_078L);                       // UNSP
        assertThat(91_480_783_837L + 315_610_920_000L).isEqualTo(407_091_703_837L);                    // GIAA
        assertThat(28_233_511_500L + 96_601_746_934L).isEqualTo(124_835_258_434L);                     // GMFI
        assertThat(24_617_054_642L + 6_154_263_660L).isEqualTo(30_771_318_302L);                       // BUVA
        assertThat(57_143_229_040L).isEqualTo(3_571_451_815L * 16);                                    // TGUK
        assertThat(1_391_304_367L + (795_892_781_660L - 695_652_183_560L) / 100).isEqualTo(2_393_710_348L);  // WICO
        assertThat(1_003_080_977L + (220_712_915_600L - 100_308_097_700L) / 50).isEqualTo(3_411_177_335L);   // MGNA
        assertThat(843_390_835L + 100_000_000L + 5_223_891L + 652_986L + 25_258_031L).isEqualTo(974_525_743L);  // SOSS
    }

    @Test
    void theCountsAreStored() {
        Map<String, Long> counts = Map.ofEntries(Map.entry("UNSP", 17_005_275_078L), Map.entry("GIAA", 407_091_703_837L),
                Map.entry("SOSS", 974_525_743L), Map.entry("GMFI", 124_835_258_434L), Map.entry("AHAP", 8_400_000_000L),
                Map.entry("BUVA", 30_771_318_302L), Map.entry("ENRG", 39_846_815_625L), Map.entry("SINI", 1_202_500_000L),
                Map.entry("TGUK", 3_571_451_815L), Map.entry("WICO", 2_393_710_348L), Map.entry("MGNA", 3_411_177_335L),
                Map.entry("LEAD", 5_799_616_328L), Map.entry("OKAS", 2_373_449_165L), Map.entry("TBMS", 734_680_000L),
                Map.entry("ZBRA", 2_510_706_263L), Map.entry("LPPF", 2_227_279_280L));
        int checked = 0;
        for (Map.Entry<String, Long> e : counts.entrySet()) {
            // up to the date of the proof: a later filing may store a later count
            List<BigDecimal> stored = jdbc.sql("""
                            SELECT s.shares_outstanding FROM share_snapshot s JOIN company c USING (company_id)
                            WHERE c.ticker = :t AND c.exchange = 'IDX' AND s.snapshot_date <= DATE '2026-11-30'
                              AND s.shares_outstanding IS NOT NULL ORDER BY s.snapshot_date DESC LIMIT 1""")
                    .param("t", e.getKey()).query(BigDecimal.class).list();
            if (!stored.isEmpty()) {
                assertThat(stored.getFirst()).as(e.getKey()).isEqualByComparingTo(BigDecimal.valueOf(e.getValue()));
                checked++;
            }
        }
        assumeTrue(checked > 0, "none of the companies is stored");
    }

    @Test
    void theWrongCountsAreGone() {
        Long wrong = jdbc.sql("""
                        SELECT count(*) FROM share_snapshot s JOIN company c USING (company_id)
                        WHERE (c.ticker, s.shares_outstanding) IN (('GIAA', 341497496254), ('SOSS', 4909414231), ('TGUK', 2857161452))""")
                .query(Long.class).single();
        assertThat(wrong).isZero();
    }
}
